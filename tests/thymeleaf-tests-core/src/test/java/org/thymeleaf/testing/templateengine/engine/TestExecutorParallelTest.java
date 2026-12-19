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
package org.thymeleaf.testing.templateengine.engine;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.testing.templateengine.context.IProcessingContextBuilder;
import org.thymeleaf.testing.templateengine.exception.TestEngineExecutionException;
import org.thymeleaf.testing.templateengine.report.AbstractTestReporter;
import org.thymeleaf.testing.templateengine.resource.StringTestResource;
import org.thymeleaf.testing.templateengine.testable.ITestable;
import org.thymeleaf.testing.templateengine.testable.TestParallelizer;


public final class TestExecutorParallelTest {

    private static final int NUM_THREADS = 3;



    @Test
    public void testAllOK() {
        final TestExecutor executor = executor(test -> context("one"));
        executor.execute("test");
        Assertions.assertTrue(executor.isAllOK());
    }


    @Test
    public void testWrongOutput() {
        final TestExecutor executor = executor(test -> context("two"));
        executor.execute("test");
        Assertions.assertFalse(executor.isAllOK());
    }


    @Test
    public void testExceptionInOneThread() {

        final IllegalStateException exception = new IllegalStateException("Context cannot be built");
        final AtomicInteger executions = new AtomicInteger();

        final TestExecutor executor = executor(test -> {
            if (executions.incrementAndGet() == 1) {
                throw exception;
            }
            return context("one");
        });

        final TestEngineExecutionException e =
                Assertions.assertThrows(TestEngineExecutionException.class, () -> executor.execute("test"));
        Assertions.assertSame(exception, e.getCause());
        Assertions.assertEquals(NUM_THREADS, executions.get());

    }


    @Test
    public void testErrorInAllThreads() {

        final AssertionError error = new AssertionError("Context cannot be built");

        final TestExecutor executor = executor(test -> {
            throw error;
        });

        Assertions.assertSame(error, Assertions.assertThrows(AssertionError.class, () -> executor.execute("test")));

    }




    private static TestExecutor executor(final IProcessingContextBuilder contextBuilder) {

        final org.thymeleaf.testing.templateengine.testable.Test test =
                new org.thymeleaf.testing.templateengine.testable.Test();
        test.setName("test");
        test.setInput(new StringTestResource("input", "<p th:text=\"${a}\">...</p>"));
        test.setOutput(new StringTestResource("output", "<p>one</p>"));
        final ITestable parallelizer = new TestParallelizer(test, NUM_THREADS);

        final TestExecutor executor = new TestExecutor("parallel", contextBuilder);
        executor.setTestableResolver((executionId, testableName) -> parallelizer);
        // Failures are expected in these tests, so they should not be reported at the console
        executor.setReporter(new AbstractTestReporter() { });
        return executor;

    }


    private static Context context(final String value) {
        final Context context = new Context();
        context.setVariable("a", value);
        return context;
    }


}
