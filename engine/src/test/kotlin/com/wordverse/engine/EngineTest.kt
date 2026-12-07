package com.wordverse.engine

import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class EngineTest(private val name: String, private val exercise: () -> Unit) {
    @Test fun invariant() = exercise()

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun tests(): Collection<Array<Any>> = EngineChecks.cases().map { (name, check) -> arrayOf(name, check) }
    }
}
