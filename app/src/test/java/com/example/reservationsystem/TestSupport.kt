package com.example.reservationsystem

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** Reemplaza Dispatchers.Main para poder probar ViewModels fuera de Android. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

/** Ejecuta el bloque y devuelve la excepción esperada; falla si no se lanza. */
suspend inline fun <reified E : Throwable> assertLanza(
    noinline bloque: suspend () -> Unit
): E {
    try {
        bloque()
    } catch (e: Throwable) {
        if (e is E) return e
        throw e
    }

    throw AssertionError(
        "Se esperaba ${E::class.java.simpleName} y no se lanzó ninguna excepción"
    )
}