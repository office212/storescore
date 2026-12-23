package com.storescore.app.data

import com.storescore.engine.model.L10n
import com.storescore.engine.session.SessionSnapshot
import kotlinx.serialization.Serializable

@Serializable
data class StoredSession(val snapshot: SessionSnapshot, val title: L10n? = null)
