package io.github.sudopydev.imageeditor

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/** The test's own main thread, given back after each test so it cannot stop the next one. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThread(private val thread: CoroutineDispatcher) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(thread)

    override fun finished(description: Description) = Dispatchers.resetMain()
}
