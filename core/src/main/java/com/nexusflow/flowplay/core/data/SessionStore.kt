package com.nexusflow.flowplay.core.data

import android.content.Context
import com.nexusflow.flowplay.core.model.StartTab
import com.nexusflow.flowplay.core.model.UserSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Sessão do usuário (nome, e-mail, convidado) e preferência "abrir o app em", persistidas em
 * SharedPreferences (simples para a demo; troque por DataStore + token real quando houver API).
 * Espelho do sessionStore do web (localStorage "flowplay.v1.session").
 */
class SessionStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _session = MutableStateFlow(readSession())
    val session: StateFlow<UserSession?> = _session.asStateFlow()

    private val _startTab = MutableStateFlow(
        prefs.getString(KEY_START_TAB, null)?.let { runCatching { StartTab.valueOf(it) }.getOrNull() } ?: StartTab.HOME,
    )
    val startTab: StateFlow<StartTab> = _startTab.asStateFlow()

    fun signIn(session: UserSession) {
        prefs.edit()
            .putString(KEY_NAME, session.name)
            .putString(KEY_EMAIL, session.email)
            .putBoolean(KEY_GUEST, session.guest)
            .apply()
        _session.value = session
    }

    fun signOut() {
        prefs.edit().remove(KEY_NAME).remove(KEY_EMAIL).remove(KEY_GUEST).apply()
        _session.value = null
    }

    fun setStartTab(tab: StartTab) {
        prefs.edit().putString(KEY_START_TAB, tab.name).apply()
        _startTab.value = tab
    }

    private fun readSession(): UserSession? {
        if (!prefs.contains(KEY_GUEST)) return null
        return UserSession(
            name = prefs.getString(KEY_NAME, "").orEmpty(),
            email = prefs.getString(KEY_EMAIL, null),
            guest = prefs.getBoolean(KEY_GUEST, false),
        )
    }

    private companion object {
        const val PREFS = "flow_play_session"
        const val KEY_NAME = "name"
        const val KEY_EMAIL = "email"
        const val KEY_GUEST = "guest"
        const val KEY_START_TAB = "start_tab"
    }
}
