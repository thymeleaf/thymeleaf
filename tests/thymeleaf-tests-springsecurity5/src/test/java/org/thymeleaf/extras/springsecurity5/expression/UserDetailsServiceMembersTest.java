/*
 * =============================================================================
 *
 *   Copyright (c) 2011-2026 Thymeleaf (http://www.thymeleaf.org)
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 * =============================================================================
 */
package org.thymeleaf.extras.springsecurity5.expression;

import java.util.Collections;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateProcessingException;
import org.thymeleaf.spring5.SpringTemplateEngine;


public class UserDetailsServiceMembersTest {


    @Test
    public void membersOfApplicationServicesCanBeCalled() {
        assertValue("John Apricot", "service.displayName('john')", new UserService());
        assertValue("3", "service.userCount", new UserService());
        assertValue("3", "service.userCount", new ManagedUserService());
    }


    @Test
    public void membersOfTheFrameworkCannotBeCalled() {
        assertForbidden("service.loadUserByUsername('john')", new UserService());
        assertForbidden("service.loadUserByUsername('john')", new ManagedUserService());
        assertForbidden("service.userExists('john')", new ManagedUserService());
        assertForbidden("service.userExists('john')", new InMemoryUserDetailsManager());
    }


    private static String process(final String expression, final UserDetailsService service) {
        return new SpringTemplateEngine().process(
                "<p th:text=\"${" + expression + "}\"></p>",
                new Context(null, Collections.singletonMap("service", service)));
    }


    private static void assertValue(final String expected, final String expression, final UserDetailsService service) {
        Assertions.assertEquals("<p>" + expected + "</p>", process(expression, service));
    }


    private static void assertForbidden(final String expression, final UserDetailsService service) {
        Throwable cause =
                Assertions.assertThrows(TemplateProcessingException.class, () -> process(expression, service));
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        Assertions.assertTrue(cause.getMessage().contains("is forbidden for type"), cause.getMessage());
    }


    public static class UserService implements UserDetailsService {

        public String displayName(final String username) {
            return "John Apricot";
        }

        public int getUserCount() {
            return 3;
        }

        @Override
        public UserDetails loadUserByUsername(final String username) {
            return new User(username, "", Collections.emptyList());
        }

    }


    public static class ManagedUserService extends InMemoryUserDetailsManager {

        public int getUserCount() {
            return 3;
        }

    }

}
