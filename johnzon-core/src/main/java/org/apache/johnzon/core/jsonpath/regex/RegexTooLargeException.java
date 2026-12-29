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

/**
 * Thrown for a valid I-Regexp that exceeds a limit of this implementation. The caller turns it into a
 * {@code JsonException}: the limit must not look like an expression that does not match.
 */
public final class RegexTooLargeException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /** Message key for more automaton instructions than allowed. */
    static final String SIZE = "path.limit.regex.size";
    /** Message key for more nested groups than allowed. */
    static final String NESTING = "path.limit.regex.nesting";

    private final String messageKey;
    private final int limit;

    RegexTooLargeException(String messageKey, int limit) {
        super(messageKey + ": " + limit, null, false, false);
        this.messageKey = messageKey;
        this.limit = limit;
    }

    /**
     * Returns the key of the message that describes the limit, with the limit as its argument.
     *
     * @return the message key
     */
    public String messageKey() {
        return messageKey;
    }

    /**
     * Returns the limit that the expression exceeds.
     *
     * @return the limit
     */
    public int limit() {
        return limit;
    }
}
