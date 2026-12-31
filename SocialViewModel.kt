package com.axion.assistant.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.axion.assistant.data.UserProfile
import com.axion.assistant.social.SocialRepository
import com.google.firebase.firestore.ListenerRegistration

/** Arkadaş arama, arkadaşlık listesi ve canlı mesajlaşma durumu. */
class SocialViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = SocialRepository(app)
    private val profile = UserProfile(app)

    val configured: Boolean = repo.isConfigured()
    val friends = mutableStateListOf<SocialRepository.Friend>()
    val hits = mutableStateListOf<SocialRepository.UserHit>()
    val messages = mutableStateListOf<SocialRepository.Msg>()

    var status by mutableStateOf("")
        private set
    var current by mutableStateOf<SocialRepository.Friend?>(null)
        private set

    private var uid: String? = null
    private var friendsReg: ListenerRegistration? = null
    private var messagesReg: ListenerRegistration? = null

    init {
        if (!configured) {
            status = "Arkadaşlık için Firebase kurulumu gerekli. KURULUM_ARKADASLIK.txt dosyasına bakın."
        } else {
            repo.signIn { id, error ->
                if (id == null) {
                    status = "Bağlanılamadı: ${error ?: "bilinmeyen hata"}"
                } else {
                    uid = id
                    syncProfile()
                    friendsReg = repo.listenFriends(id) { list ->
                        friends.clear()
                        friends.addAll(list)
                    }
                }
            }
        }
    }

    /** Kendi adını sunucudaki profiline yazar; böylece arkadaşlar seni isimle bulabilir. */
    fun syncProfile() {
        val me = uid ?: return
        if (profile.name.isNotBlank()) repo.saveProfile(me, profile.name)
    }

    fun search(term: String) {
        if (!configured) return
        status = "Aranıyor..."
        repo.search(term) { list, error ->
            hits.clear()
            hits.addAll(list)
            status = when {
                error != null -> error
                list.isEmpty() -> "Bu isimde kullanıcı bulunamadı."
                else -> ""
            }
        }
    }

    fun isFriend(otherUid: String): Boolean = friends.any { it.uid == otherUid }

    fun addFriend(hit: SocialRepository.UserHit) {
        val me = uid ?: return
        repo.addFriend(me, profile.name.ifBlank { "Kullanıcı" }, hit) { error ->
            status = error ?: "${hit.name} arkadaş olarak eklendi."
        }
    }

    fun openChat(friend: SocialRepository.Friend) {
        val me = uid ?: return
        messagesReg?.remove()
        messages.clear()
        current = friend
        messagesReg = repo.listenMessages(friend.pairId, me) { list ->
            messages.clear()
            messages.addAll(list)
        }
    }

    fun closeChat() {
        messagesReg?.remove()
        messagesReg = null
        messages.clear()
        current = null
    }

    fun send(text: String) {
        val me = uid ?: return
        val friend = current ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        repo.send(friend.pairId, me, clean)
    }

    override fun onCleared() {
        friendsReg?.remove()
        messagesReg?.remove()
        super.onCleared()
    }
}
