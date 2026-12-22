package com.idoz.taskmanager

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.withTimeout

/**
 * ViewModels créés par un test, arrêtés à la fin dans le bon ordre : leurs collectes d'abord (en
 * attendant le travail en cours), puis la base, puis `Dispatchers.Main`. Sans cela, une émission de
 * Room qui reprend sur Main pendant `resetMain` fait échouer le test, ou le suivant
 * (« Dispatchers.Main is used concurrently with setting it », vu sur la PR 64).
 */
class ViewModels {
    private val created = mutableListOf<ViewModel>()

    fun <T : ViewModel> track(vm: T): T = vm.also { created += it }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun close(env: TestEnv) {
        runBlocking { withTimeout(10_000) { created.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } } }
        env.close()
        Dispatchers.resetMain()
    }
}
