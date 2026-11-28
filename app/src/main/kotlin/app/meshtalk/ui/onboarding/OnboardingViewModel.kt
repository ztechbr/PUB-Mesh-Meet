package app.meshtalk.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.meshtalk.core.model.DisplayName
import app.meshtalk.data.identity.ProfileStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingState(
    val name: String = "",
    val shortId: String = "",
    val backgroundRelayEnabled: Boolean = true,
) {
    /** data-model.md LocalIdentity.displayName: 1–32 chars after trimming. */
    val isNameValid: Boolean get() = DisplayName.validate(name) != null
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val profile: ProfileStore,
) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val current = profile.profile.first()
            val shortId = profile.localPeerId().shortId.toString()
            _state.update {
                it.copy(
                    name = if (it.name.isEmpty()) current.displayName.orEmpty() else it.name,
                    shortId = shortId,
                    backgroundRelayEnabled = current.backgroundRelayEnabled,
                )
            }
        }
    }

    fun onNameChange(name: String) {
        if (name.length <= DisplayName.MAX_LENGTH * 2) _state.update { it.copy(name = name) }
    }

    fun saveName(onSaved: () -> Unit) {
        if (!_state.value.isNameValid) return
        viewModelScope.launch {
            profile.setDisplayName(_state.value.name)
            onSaved()
        }
    }

    fun onBackgroundRelayChange(enabled: Boolean) = _state.update { it.copy(backgroundRelayEnabled = enabled) }

    fun finish(onDone: () -> Unit) {
        viewModelScope.launch {
            profile.setBackgroundRelayEnabled(_state.value.backgroundRelayEnabled)
            profile.completeOnboarding()
            onDone()
        }
    }
}
