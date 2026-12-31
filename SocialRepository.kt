package com.axion.assistant.social

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.util.Locale

/**
 * Firebase (Auth + Firestore) üzerinden isim arama, arkadaş ekleme ve canlı mesajlaşma.
 * Firebase kurulu değilse hiçbir Firebase çağrısı yapılmaz.
 */
class SocialRepository(private val context: Context) {

    data class UserHit(val uid: String, val name: String)
    data class Friend(val uid: String, val name: String, val pairId: String)
    data class Msg(val id: String, val fromMe: Boolean, val text: String, val time: Long)

    private val turkish = Locale("tr", "TR")

    fun isConfigured(): Boolean = FirebaseApp.getApps(context).isNotEmpty()

    fun currentUid(): String? = FirebaseAuth.getInstance().currentUser?.uid

    fun signIn(onDone: (String?, String?) -> Unit) {
        val auth = FirebaseAuth.getInstance()
        val current = auth.currentUser
        if (current != null) {
            onDone(current.uid, null)
            return
        }
        auth.signInAnonymously()
            .addOnSuccessListener { result -> onDone(result.user?.uid, null) }
            .addOnFailureListener { e -> onDone(null, e.message ?: "Giriş yapılamadı") }
    }

    fun saveProfile(uid: String, name: String) {
        FirebaseFirestore.getInstance().collection("users").document(uid)
            .set(mapOf("name" to name, "nameLower" to name.lowercase(turkish)), SetOptions.merge())
    }

    /** İsim ön ekine göre arar: "Bil" yazınca "Bilal" bulunur. */
    fun search(term: String, onResult: (List<UserHit>, String?) -> Unit) {
        val key = term.trim().lowercase(turkish)
        if (key.isEmpty()) {
            onResult(emptyList(), null)
            return
        }
        val me = currentUid()
        FirebaseFirestore.getInstance().collection("users")
            .whereGreaterThanOrEqualTo("nameLower", key)
            .whereLessThan("nameLower", key + "\uf8ff")
            .limit(20)
            .get()
            .addOnSuccessListener { snap ->
                val hits = snap.documents
                    .filter { it.id != me }
                    .map { UserHit(it.id, it.getString("name") ?: "İsimsiz") }
                onResult(hits, null)
            }
            .addOnFailureListener { e -> onResult(emptyList(), e.message ?: "Arama yapılamadı") }
    }

    fun pairId(a: String, b: String): String = listOf(a, b).sorted().joinToString("_")

    fun addFriend(me: String, myName: String, other: UserHit, onDone: (String?) -> Unit) {
        val data = hashMapOf<String, Any>(
            "members" to listOf(me, other.uid),
            "names" to mapOf(me to myName, other.uid to other.name),
            "createdAt" to FieldValue.serverTimestamp()
        )
        FirebaseFirestore.getInstance().collection("friendships")
            .document(pairId(me, other.uid))
            .set(data)
            .addOnSuccessListener { onDone(null) }
            .addOnFailureListener { e -> onDone(e.message ?: "Eklenemedi") }
    }

    fun listenFriends(me: String, onChange: (List<Friend>) -> Unit): ListenerRegistration =
        FirebaseFirestore.getInstance().collection("friendships")
            .whereArrayContains("members", me)
            .addSnapshotListener { snap, _ ->
                val friends = snap?.documents?.mapNotNull { doc ->
                    val members = doc.get("members") as? List<*> ?: return@mapNotNull null
                    val other = members.firstOrNull { it != me } as? String ?: return@mapNotNull null
                    val names = doc.get("names") as? Map<*, *>
                    val name = names?.get(other) as? String ?: "Arkadaş"
                    Friend(other, name, doc.id)
                } ?: emptyList()
                onChange(friends.sortedBy { it.name })
            }

    fun listenMessages(pairId: String, me: String, onChange: (List<Msg>) -> Unit): ListenerRegistration =
        FirebaseFirestore.getInstance().collection("chats").document(pairId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, _ ->
                val msgs = snap?.documents?.map { doc ->
                    Msg(
                        id = doc.id,
                        fromMe = doc.getString("from") == me,
                        text = doc.getString("text") ?: "",
                        time = doc.getTimestamp("createdAt")?.toDate()?.time ?: System.currentTimeMillis()
                    )
                } ?: emptyList()
                onChange(msgs)
            }

    fun send(pairId: String, me: String, text: String) {
        FirebaseFirestore.getInstance().collection("chats").document(pairId)
            .collection("messages")
            .add(mapOf("from" to me, "text" to text, "createdAt" to FieldValue.serverTimestamp()))
    }
}
