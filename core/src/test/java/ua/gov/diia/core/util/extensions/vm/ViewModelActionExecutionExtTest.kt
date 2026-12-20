package ua.gov.diia.core.util.extensions.vm

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ua.gov.diia.core.models.dialogs.TemplateDialogModel
import ua.gov.diia.core.rules.MainDispatcherRule
import ua.gov.diia.core.util.delegation.WithErrorHandling
import ua.gov.diia.core.util.delegation.WithErrorHandlingOnFlow
import ua.gov.diia.core.util.delegation.WithRetryLastAction
import ua.gov.diia.core.util.event.UiDataEvent
import ua.gov.diia.core.util.state.Loader

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelActionExecutionExtTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `executeAction does not handle CancellationException`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = FakeErrorHandlingVm()
        val progress = MutableLiveData<Boolean>()
        val content = MutableLiveData<Boolean>()
        val error = MutableLiveData<Boolean>()

        vm.executeAction(progress, content, error, mainDispatcherRule.testDispatcher) {
            throw CancellationException("cancelled")
        }
        advanceUntilIdle()

        assertEquals(0, vm.consumed)
        assertEquals(0, vm.resets)
        assertFalse(error.value ?: false)
        assertFalse(progress.value ?: true)
        assertTrue(content.value == true)
    }

    @Test
    fun `executeAction still handles non-cancellation exceptions`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = FakeErrorHandlingVm()
        val progress = MutableLiveData<Boolean>()
        val content = MutableLiveData<Boolean>()
        val error = MutableLiveData<Boolean>()

        vm.executeAction(progress, content, error, mainDispatcherRule.testDispatcher) {
            throw IllegalStateException("boom")
        }
        advanceUntilIdle()

        assertEquals(1, vm.consumed)
        assertTrue(error.value == true)
        assertFalse(progress.value ?: true)
        assertTrue(content.value == true)
    }

    @Test
    fun `executeActionOnFlow does not handle CancellationException`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = FakeErrorHandlingOnFlowVm()
        val loader = MutableStateFlow(Loader())
        val progress = MutableStateFlow(false)
        val content = MutableStateFlow(false)
        val error = MutableStateFlow(false)

        vm.executeActionOnFlow(loader, progress, content, error, mainDispatcherRule.testDispatcher) {
            throw CancellationException("cancelled")
        }
        advanceUntilIdle()

        assertEquals(0, vm.consumed)
        assertEquals(0, vm.resets)
        assertFalse(error.value)
        assertFalse(progress.value)
        assertTrue(content.value)
    }

    @Test
    fun `executeActionOnFlow still handles non-cancellation exceptions`() = runTest(mainDispatcherRule.testDispatcher) {
        val vm = FakeErrorHandlingOnFlowVm()
        val loader = MutableStateFlow(Loader())
        val progress = MutableStateFlow(false)
        val content = MutableStateFlow(false)
        val error = MutableStateFlow(false)

        vm.executeActionOnFlow(loader, progress, content, error, mainDispatcherRule.testDispatcher) {
            throw IllegalStateException("boom")
        }
        advanceUntilIdle()

        assertEquals(1, vm.consumed)
        assertTrue(error.value)
        assertFalse(progress.value)
        assertTrue(content.value)
    }

    private class FakeErrorHandlingVm : ViewModel(), WithErrorHandling, WithRetryLastAction {
        var consumed = 0
        var resets = 0
        private var storedAction: (() -> Unit)? = null
        private val dialog = MutableLiveData<UiDataEvent<TemplateDialogModel>>()
        override val showTemplateDialog: LiveData<UiDataEvent<TemplateDialogModel>> = dialog

        override fun consumeException(exception: Exception, key: String, needRetry: Boolean) { consumed++ }
        override fun resetErrorCounter() { resets++ }
        override fun retryLastAction() { storedAction?.invoke() }
        override fun setLastAction(action: () -> Unit) { storedAction = action }
        override fun showTemplateDialog(templateDialog: TemplateDialogModel, key: String) = Unit
    }

    private class FakeErrorHandlingOnFlowVm : ViewModel(), WithErrorHandlingOnFlow, WithRetryLastAction {
        var consumed = 0
        var resets = 0
        private var storedAction: (() -> Unit)? = null
        private val dialog = MutableSharedFlow<UiDataEvent<TemplateDialogModel>>()
        override val showTemplateDialog: SharedFlow<UiDataEvent<TemplateDialogModel>> = dialog

        override fun consumeException(exception: Exception, key: String, needRetry: Boolean) { consumed++ }
        override fun resetErrorCounter() { resets++ }
        override fun retryLastAction() { storedAction?.invoke() }
        override fun setLastAction(action: () -> Unit) { storedAction = action }
        override fun showTemplateDialog(templateDialog: TemplateDialogModel, key: String) = Unit
    }
}
