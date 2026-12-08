package com.tabby.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tabby.app.TabbyApp
import com.tabby.app.data.GroupView
import com.tabby.app.data.Profile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val repo = (app as TabbyApp).repo
    val groups: StateFlow<List<GroupView>?> = repo.groups.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val profile: StateFlow<Profile> = repo.prefs.profile
    val sync = repo.sync

    fun launch(block: suspend () -> Unit) = viewModelScope.launch { block() }
    fun refresh() = launch { repo.syncAll() }
    init { refresh() }
}
