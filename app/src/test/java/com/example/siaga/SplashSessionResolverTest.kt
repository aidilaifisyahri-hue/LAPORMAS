package com.example.siaga

import com.example.siaga.helpers.SplashDestination
import com.example.siaga.helpers.SplashSessionResolver
import com.example.siaga.helpers.SplashUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class SplashSessionResolverTest {

    @Test
    fun resolve_returnsHome_whenTokenPresent() {
        val resolver = SplashSessionResolver { "token_123" }

        val state = resolver.resolve("fallback")

        assertEquals(SplashUiState.Navigate(SplashDestination.HOME), state)
    }

    @Test
    fun resolve_returnsLogin_whenTokenNull() {
        val resolver = SplashSessionResolver { null }

        val state = resolver.resolve("fallback")

        assertEquals(SplashUiState.Navigate(SplashDestination.LOGIN), state)
    }

    @Test
    fun resolve_returnsLogin_whenTokenBlank() {
        val resolver = SplashSessionResolver { "   " }

        val state = resolver.resolve("fallback")

        assertEquals(SplashUiState.Navigate(SplashDestination.LOGIN), state)
    }

    @Test
    fun resolve_returnsError_whenStoreThrows() {
        val resolver = SplashSessionResolver { throw IllegalStateException("Prefs tidak terbaca") }

        val state = resolver.resolve("fallback")

        assertEquals(SplashUiState.Error("Prefs tidak terbaca"), state)
    }

    @Test
    fun resolve_returnsFallbackError_whenExceptionHasNoMessage() {
        val resolver = SplashSessionResolver { throw IllegalStateException() }

        val state = resolver.resolve("fallback")

        assertEquals(SplashUiState.Error("fallback"), state)
    }
}
