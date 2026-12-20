package com.qingwen.ai.data

import com.qingwen.ai.network.EndpointResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProviderValidationTest {
    @Test
    fun parseModelsAcceptsNewlinesAndCommasAndRemovesDuplicates() {
        assertEquals(
            listOf("deepseek-flash", "deepseek-v4-pro", "my-model"),
            ProviderValidation.parseModels(" deepseek-flash \n deepseek-v4-pro, deepseek-flash，my-model\n\n"),
        )
    }

    @Test
    fun validatesFieldsAndKey() {
        assertNotNull(ProviderValidation.validateName(""))
        assertNull(ProviderValidation.validateName("DeepSeek 官方"))
        assertNotNull(ProviderValidation.validateModels(emptyList()))
        assertNotNull(ProviderValidation.validateModels(listOf("bad model")))
        assertNotNull(ProviderValidation.validateApiKey("", hasExistingKey = false))
        assertNull(ProviderValidation.validateApiKey("", hasExistingKey = true))
        assertNotNull(ProviderValidation.validateApiKey("sk-test\nInjected", hasExistingKey = true))
        assertNull(ProviderValidation.validateApiKey("sk-test", hasExistingKey = false))
    }

    @Test
    fun urlValidationRequiresHttps() {
        assertNull(EndpointResolver.validateMessage("https://api.deepseek.com"))
        assertNotNull(EndpointResolver.validateMessage("http://api.deepseek.com"))
        assertNotNull(EndpointResolver.validateMessage(""))
    }
}
