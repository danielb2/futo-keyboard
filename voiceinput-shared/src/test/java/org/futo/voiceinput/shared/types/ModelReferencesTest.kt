package org.futo.voiceinput.shared.types

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelReferencesTest {
    @Test
    fun deletesOnlyModelsWithoutARemainingReference() {
        assertEquals(
            setOf("last-reference"),
            unreferencedModels(
                listOf("shared-model", "last-reference"),
                listOf("shared-model")
            )
        )
    }

    @Test
    fun keepsEveryModelThatIsStillReferenced() {
        assertTrue(
            unreferencedModels(
                listOf("shared-model"),
                listOf("shared-model")
            ).isEmpty()
        )
    }

    @Test
    fun deletesAllModelsWhenNoReferencesRemain() {
        assertEquals(
            setOf("first", "second"),
            unreferencedModels(listOf("first", "second"), emptyList())
        )
    }
}
