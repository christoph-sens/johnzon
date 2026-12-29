/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership. The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.apache.johnzon.core.jsonpath.regex;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The compiled patterns that one {@code match()} or {@code search()} call of a query read from documents,
 * as in {@code match(@.value, @.pattern)}. Each call has its own cache, so patterns from one query's
 * documents cannot evict those of another query, and a cache holds at most {@link #MAX_ENTRIES} expressions
 * with at most {@link #MAX_INSTRUCTIONS} instructions together. When it is full it is cleared, as patterns
 * usually repeat and a full cache means unusual input.
 *
 * <p>Queries are evaluated concurrently, so reads are lock-free and changes hold the cache's lock.
 */
public final class RegexCache {

    /** Maximum number of expressions per call. */
    static final int MAX_ENTRIES = 64;

    /** Maximum number of automaton instructions of the expressions per call, by default. */
    static final long MAX_INSTRUCTIONS = 2L * IRegexp.MAX_PROGRAM_SIZE;

    private final Map<String, Outcome> entries = new ConcurrentHashMap<>();

    /** Instructions of the expressions in {@link #entries}; guarded by the lock. */
    private long instructions;

    /** Maximum number of automaton instructions per expression. */
    private final int maxProgramSize;

    /** Maximum number of automaton instructions of the cached expressions together. */
    private final long maxInstructions;

    /** Creates an empty cache, one per {@code match()} or {@code search()} call of a query. */
    public RegexCache() {
        this(IRegexp.MAX_PROGRAM_SIZE);
    }

    /**
     * Creates an empty cache for expressions of at most {@code maxProgramSize} instructions; together they
     * may have twice as many.
     *
     * @param maxProgramSize the maximum number of automaton instructions per expression
     */
    public RegexCache(int maxProgramSize) {
        this.maxProgramSize = maxProgramSize;
        this.maxInstructions = 2L * maxProgramSize;
    }

    /**
     * Returns the compiled expression, or empty if {@code regexp} is not a valid I-Regexp.
     *
     * @param regexp the expression, typically read from a document
     * @return the compiled expression, or empty if {@code regexp} is not a valid I-Regexp
     * @throws RegexTooLargeException if {@code regexp} is valid, but exceeds a limit
     */
    public Optional<IRegexp> get(String regexp) {
        Outcome cached = entries.get(regexp);
        if (cached != null) {
            return cached.get();
        }
        Outcome compiled = compile(regexp);
        long weight = compiled.regexp.map(r -> (long) r.programSize()).orElse(1L);
        synchronized (this) {
            if (entries.size() >= MAX_ENTRIES || instructions + weight > maxInstructions) {
                for (Outcome evicted : entries.values()) {
                    evicted.regexp.ifPresent(IRegexp::retire);
                }
                entries.clear();
                instructions = 0;
            }
            Outcome concurrent = entries.putIfAbsent(regexp, compiled);
            if (concurrent != null) {
                return concurrent.get();
            }
            instructions += weight;
        }
        return compiled.get();
    }

    private Outcome compile(String regexp) {
        try {
            return new Outcome(IRegexp.compile(regexp, maxProgramSize), null);
        } catch (RegexTooLargeException e) {
            return new Outcome(Optional.<IRegexp>empty(), e);
        }
    }

    /** What compiling an expression gave: the expression, empty if it is invalid, or the limit it exceeds. */
    private static final class Outcome {
        final Optional<IRegexp> regexp;
        private final RegexTooLargeException tooLarge;

        Outcome(Optional<IRegexp> regexp, RegexTooLargeException tooLarge) {
            this.regexp = regexp;
            this.tooLarge = tooLarge;
        }

        Optional<IRegexp> get() {
            if (tooLarge != null) {
                throw tooLarge;
            }
            return regexp;
        }
    }

    /** Number of cached expressions; for tests. */
    int size() {
        return entries.size();
    }

    /** Instructions of the cached expressions; for tests. */
    synchronized long instructions() {
        return instructions;
    }
}
