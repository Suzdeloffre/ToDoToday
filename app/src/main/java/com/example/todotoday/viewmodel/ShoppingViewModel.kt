package com.example.todotoday.viewmodel

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.todotoday.data.model.ShoppingItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.random.Random

internal val Context.shoppingDataStore by preferencesDataStore(name = "shopping_list")
internal val SHOPPING_ITEMS_KEY = stringPreferencesKey("shopping_items_json")

class ShoppingViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val json = Json { ignoreUnknownKeys = true }

    private val _items = MutableStateFlow<List<ShoppingItem>>(emptyList())
    val items: StateFlow<List<ShoppingItem>> = _items.asStateFlow()

    init {
        loadItems()
    }

    fun addItem(label: String) {
        val value = label.trim()
        if (value.isBlank()) return

        val newItem = ShoppingItem(
            id = System.currentTimeMillis() + Random.nextLong(0, 1_000_000),
            label = value,
            checked = false
        )

        _items.value = _items.value + newItem
        persistItems()
    }

    fun toggleItem(itemId: Long, checked: Boolean) {
        _items.value = _items.value.map { item ->
            if (item.id == itemId) item.copy(checked = checked) else item
        }
        persistItems()
    }

    fun removeItem(itemId: Long) {
        _items.value = _items.value.filterNot { it.id == itemId }
        persistItems()
    }

    fun moveItem(fromIndex: Int, toIndex: Int) {
        val current = _items.value.toMutableList()
        if (fromIndex !in current.indices || toIndex !in current.indices || fromIndex == toIndex) return

        val moved = current.removeAt(fromIndex)
        current.add(toIndex, moved)
        _items.value = current
        persistItems()
    }

    /** Observes the store, so an import done from Settings is reflected live. */
    private fun loadItems() {
        viewModelScope.launch {
            appContext.shoppingDataStore.data.collect { prefs ->
                val encoded = prefs[SHOPPING_ITEMS_KEY]
                if (encoded.isNullOrBlank()) {
                    _items.value = listOf(
                        ShoppingItem(id = 1L, label = "Lait"),
                        ShoppingItem(id = 2L, label = "Pain"),
                        ShoppingItem(id = 3L, label = "Œufs")
                    )
                    persistItems()
                } else {
                    val loaded = runCatching {
                        json.decodeFromString(ListSerializer(ShoppingItem.serializer()), encoded)
                    }.getOrElse { emptyList() }
                    if (loaded != _items.value) _items.value = loaded
                }
            }
        }
    }

    private fun persistItems() {
        viewModelScope.launch {
            val encoded = json.encodeToString(
                ListSerializer(ShoppingItem.serializer()),
                _items.value
            )
            appContext.shoppingDataStore.edit { prefs ->
                prefs[SHOPPING_ITEMS_KEY] = encoded
            }
        }
    }
}
