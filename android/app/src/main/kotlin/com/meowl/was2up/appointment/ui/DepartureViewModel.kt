package com.meowl.was2up.appointment.ui

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.meowl.was2up.R
import com.meowl.was2up.appointment.domain.AppointmentErrorCode
import com.meowl.was2up.appointment.domain.AppointmentNotFoundException
import com.meowl.was2up.appointment.domain.AppointmentPhase
import com.meowl.was2up.appointment.domain.AppointmentRepository
import com.meowl.was2up.appointment.domain.KEYWORD_MAX_LENGTH
import com.meowl.was2up.appointment.domain.MY_KEYWORDS_MAX
import com.meowl.was2up.appointment.domain.MyParticipationRepository
import com.meowl.was2up.appointment.domain.StartPoint
import com.meowl.was2up.common.network.AppError
import com.meowl.was2up.common.ui.UiState
import com.meowl.was2up.common.ui.toErrorState
import com.meowl.was2up.navigation.DepartureRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 키워드를 처음 정할 때 눌러 넣을 수 있는 예시. */
val SUGGESTED_KEYWORDS = listOf("한식", "일식", "중식", "양식", "고기", "카페")

data class DepartureUiState(
    /** 내 참여 정보를 불러오는 상태. */
    val form: UiState<Unit> = UiState.Loading,
    /** 고른 출발지. null이면 정하지 않았다. */
    val start: StartPoint? = null,
    /** 프로필의 집. 아직 입력하지 않았으면 null. */
    val home: StartPoint? = null,
    val keywords: List<String> = emptyList(),
    val keywordInput: String = "",
    val isSaving: Boolean = false,
    @param:StringRes val errorRes: Int? = null,
    val isSaved: Boolean = false,
) {
    val isStartHome: Boolean
        get() = start != null && home != null && start.lat == home.lat && start.lng == home.lng

    val canAddKeyword: Boolean
        get() = keywords.size < MY_KEYWORDS_MAX && keywordInput.trim().let { it.isNotEmpty() && it !in keywords }

    val suggestions: List<String>
        get() = if (keywords.size < MY_KEYWORDS_MAX) SUGGESTED_KEYWORDS - keywords.toSet() else emptyList()
}

/**
 * SCR-06 내 출발지와 음식 키워드(FR-A-08, FR-A-09).
 * 출발지를 정하지 않은 참여자는 다른 사람이 추천을 받을 때 빠지므로, 집에서 출발도 한 번에 정할 수 있게 한다.
 */
@HiltViewModel
class DepartureViewModel internal constructor(
    private val appointmentId: Long,
    private val repository: AppointmentRepository,
    private val mine: MyParticipationRepository,
) : ViewModel() {

    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        repository: AppointmentRepository,
        mine: MyParticipationRepository,
    ) : this(savedStateHandle.toRoute<DepartureRoute>().appointmentId, repository, mine)

    private val _uiState = MutableStateFlow(DepartureUiState())
    val uiState: StateFlow<DepartureUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(form = UiState.Loading) }
            try {
                val detail = repository.getAppointment(appointmentId)
                val me = detail.participants.firstOrNull { it.isMe } ?: throw AppointmentNotFoundException(appointmentId)
                if (detail.phase != AppointmentPhase.UPCOMING) {
                    _uiState.update { it.copy(form = UiState.Error(R.string.departure_unavailable)) }
                    return@launch
                }
                _uiState.update {
                    it.copy(form = UiState.Success(Unit), start = me.start, keywords = me.keywords, home = loadHome())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: AppointmentNotFoundException) {
                _uiState.update { it.copy(form = UiState.Error(R.string.appointment_not_found)) }
            } catch (e: Exception) {
                _uiState.update { it.copy(form = e.toErrorState()) }
            }
        }
    }

    /** 집을 못 불러와도 화면은 연다. "집에서 출발" 버튼만 숨는다. */
    private suspend fun loadHome(): StartPoint? = try {
        mine.getMyHome()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    fun onStartSelected(start: StartPoint) {
        _uiState.update { it.copy(start = start, errorRes = null) }
    }

    /** 집 주소 문자열은 참여자에게 보이므로 보내지 않고, 추천 계산에 필요한 좌표만 출발지로 쓴다. */
    fun useHome() {
        val home = _uiState.value.home ?: return
        onStartSelected(home.copy(label = null, address = null))
    }

    fun clearStart() {
        _uiState.update { it.copy(start = null, errorRes = null) }
    }

    fun onKeywordInputChange(value: String) {
        _uiState.update { it.copy(keywordInput = value.take(KEYWORD_MAX_LENGTH), errorRes = null) }
    }

    /** 입력 칸의 키워드를 넣는다. 같은 키워드는 한 번만 넣고, 최대 개수를 넘지 않는다. */
    fun addKeyword() {
        val state = _uiState.value
        if (!state.canAddKeyword) return
        _uiState.update { it.copy(keywords = it.keywords + it.keywordInput.trim(), keywordInput = "") }
    }

    fun addSuggestion(keyword: String) {
        _uiState.update {
            if (keyword in it.keywords || it.keywords.size >= MY_KEYWORDS_MAX) it else it.copy(keywords = it.keywords + keyword)
        }
    }

    fun removeKeyword(keyword: String) {
        _uiState.update { it.copy(keywords = it.keywords - keyword) }
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving || state.form !is UiState.Success) return
        _uiState.update { it.copy(isSaving = true, errorRes = null) }
        viewModelScope.launch {
            try {
                mine.updateMine(appointmentId, state.start, state.keywords)
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errorRes = if (e is AppError && e.code == AppointmentErrorCode.CANCELED) {
                    R.string.appointment_already_canceled
                } else {
                    e.toErrorState().messageRes
                }
                _uiState.update { it.copy(isSaving = false, errorRes = errorRes) }
            }
        }
    }
}
