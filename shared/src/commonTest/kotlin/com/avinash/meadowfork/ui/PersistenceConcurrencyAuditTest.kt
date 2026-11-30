package com.avinash.meadowfork.ui

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateObserver
import com.avinash.meadowfork.ecology.AddAnimals
import com.avinash.meadowfork.ecology.EcoEngine
import com.avinash.meadowfork.ecology.Presets
import com.avinash.meadowfork.ecology.RemoveSpecies
import com.avinash.meadowfork.ecology.SaveCodec
import com.avinash.meadowfork.ecology.SetDrought
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PersistenceConcurrencyAuditTest {
    private val config = Presets.all.first { it.id == "savanna-classic" }.config

    @Test
    fun pausingPublishesTheCurrentDayToAnObservingHud() {
        val session = SandboxSession(config)
        val scope = Any()
        var displayedDay = -1
        val observer = SnapshotStateObserver { callback -> callback() }
        lateinit var render: () -> Unit
        val invalidate: (Any) -> Unit = { render() }
        render = {
            observer.observeReads(scope, invalidate) { displayedDay = session.live.day }
        }
        observer.start()
        try {
            render()
            while (session.primary.day == 0) {
                session.advance(0.04f)
                Snapshot.sendApplyNotifications()
            }
            session.playing = false
            Snapshot.sendApplyNotifications()
            assertEquals(session.primary.day, displayedDay)
        } finally {
            observer.stop()
            observer.clear()
        }
    }

    @Test
    fun resettingWhileRunAheadIsSuspendedKeepsTheResetWorld() {
        val worker = QueuedWorker()
        val session = SandboxSession(config, workerDispatcher = worker)
        val work = begin { session.skipDays(1) }
        assertTrue(session.busy)
        session.restart()
        val reset = session.primary.stateHash()
        worker.finish()
        work.check()
        assertEquals(0, session.primary.tick)
        assertEquals(reset, session.primary.stateHash())
        assertFalse(session.busy)
    }

    @Test
    fun interventionWhileRunAheadIsSuspendedIsNotLost() {
        val worker = QueuedWorker()
        val session = SandboxSession(config, workerDispatcher = worker)
        val work = begin { session.skipDays(1) }
        session.apply(SetDrought(true))
        val changed = session.primary.stateHash()
        worker.finish()
        work.check()
        assertTrue(session.primary.drought)
        assertEquals(changed, session.primary.stateHash())
    }

    @Test
    fun endingAnExperimentWhileRunAheadIsSuspendedCannotResurrectTheBranch() {
        val worker = QueuedWorker()
        val session = SandboxSession(config, workerDispatcher = worker)
        session.startWhatIf(RemoveSpecies("lion"))
        val work = begin { session.skipDays(1) }
        session.endWhatIf(keepChanged = true)
        val kept = session.primary.stateHash()
        worker.finish()
        work.check()
        assertFalse(session.comparing)
        assertNull(session.alternate)
        assertEquals(kept, session.primary.stateHash())
    }

    @Test
    fun oldWorkCannotClearTheBusyStateOfANewerRun() {
        val worker = QueuedWorker()
        val session = SandboxSession(config, workerDispatcher = worker)
        val old = begin { session.skipDays(1) }
        session.restart()
        val fresh = begin { session.skipDays(2) }
        worker.next()
        old.check()
        assertTrue(session.busy)
        worker.finish()
        fresh.check()
        assertEquals(48, session.primary.tick)
        assertFalse(session.busy)
    }

    @Test
    fun repeatResultsFromAReplacedExperimentAreDiscarded() {
        val worker = QueuedWorker()
        val session = SandboxSession(config, workerDispatcher = worker)
        session.startWhatIf(RemoveSpecies("lion"))
        val work = begin { session.repeatAcrossSeeds(1) }
        session.restart()
        worker.finish()
        work.check()
        assertNull(session.repeat)
        assertFalse(session.repeating)
        assertFalse(session.comparing)
    }

    @Test
    fun backgroundingDuringARepeatDoesNotResumePlayback() {
        val worker = QueuedWorker()
        val session = SandboxSession(config, workerDispatcher = worker)
        session.startWhatIf(RemoveSpecies("lion"))
        val work = begin { session.repeatAcrossSeeds(1) }
        assertFalse(session.playing)
        session.playing = false
        worker.finish()
        work.check()
        assertFalse(session.playing)
    }

    @Test
    fun uninterruptedRepeatRestoresPlayback() {
        val worker = QueuedWorker()
        val session = SandboxSession(config, workerDispatcher = worker)
        session.startWhatIf(RemoveSpecies("lion"))
        val work = begin { session.repeatAcrossSeeds(1) }
        worker.finish()
        work.check()
        assertTrue(session.playing)
        assertEquals(1, session.repeat!!.size)
        assertFalse(session.repeating)
    }

    @Test
    fun normalRunAheadKeepsBranchesSynchronizedAndSwitchingDoesNotMutateThem() {
        val worker = QueuedWorker()
        val session = SandboxSession(config, workerDispatcher = worker)
        session.startWhatIf(AddAnimals("zebra", 2))
        val original = session.primary.copy()
        val changed = session.alternate!!.copy()
        repeat(10) { session.viewingAlternate = !session.viewingAlternate }
        assertEquals(original.stateHash(), session.primary.stateHash())
        assertEquals(changed.stateHash(), session.alternate!!.stateHash())
        val work = begin { session.skipDays(2) }
        worker.finish()
        work.check()
        EcoEngine.run(original, 48)
        EcoEngine.run(changed, 48)
        assertEquals(original.stateHash(), session.primary.stateHash())
        assertEquals(changed.stateHash(), session.alternate!!.stateHash())
        assertEquals(session.primary.tick, session.alternate!!.tick)
        session.endWhatIf(keepChanged = true)
        val save = session.capture("Kept changed world")
        assertEquals(session.primary.stateHash(), SaveCodec.restore(save).stateHash())
    }

    private class QueuedWorker : CoroutineDispatcher() {
        private val tasks = ArrayList<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) { tasks += block }
        fun next() { tasks.removeAt(0).run() }
        fun finish() { while (tasks.isNotEmpty()) next() }
    }

    private class Completion {
        var result: Result<Unit>? = null
        fun check() { assertTrue(result != null, "Coroutine did not finish"); result!!.getOrThrow() }
    }

    private fun begin(block: suspend () -> Unit): Completion = Completion().also { completion ->
        block.startCoroutine(object : Continuation<Unit> {
            override val context: CoroutineContext = EmptyCoroutineContext
            override fun resumeWith(result: Result<Unit>) { completion.result = result }
        })
    }
}
