package com.axion.assistant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.axion.assistant.social.SocialRepository
import com.axion.assistant.viewmodel.SocialViewModel

private const val SETUP_HINT = "Arkadaşlık için Firebase kurulumu gerekli. Kurulum adımları KURULUM_ARKADASLIK.txt dosyasında."

/** Tam ekran arkadaşlar ekranı: isimle arama, arkadaş ekleme ve canlı mesajlaşma. */
@Composable
fun FriendsScreen(onClose: () -> Unit) {
    val social: SocialViewModel = viewModel()
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) { social.syncProfile() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AxionBlack)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            val friend = social.current
            if (friend != null) {
                FriendChat(social, friend)
            } else {
                FriendList(social, query, onQueryChange = { query = it }, onClose = onClose)
            }
        }
    }
}

@Composable
private fun ColumnScope.FriendList(
    social: SocialViewModel,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Arkadaşlar",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = AxionWhite,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClose) {
            Icon(Icons.Filled.Close, contentDescription = "Kapat", tint = AxionWhite)
        }
    }
    if (social.status.isNotBlank()) {
        Text(social.status, color = AxionGray, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
    }
    if (!social.configured) {
        Text(SETUP_HINT, color = AxionGray, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp))
        return
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        TextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            modifier = Modifier.weight(1f),
            placeholder = { Text("İsim yazın, örn. Bilal", color = AxionGray) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { social.search(query) }),
            colors = fieldColors()
        )
        TextButton(onClick = { social.search(query) }) {
            Text("Ara", color = AxionWhite)
        }
    }

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        if (social.hits.isNotEmpty()) {
            item { SectionTitle("Sonuçlar") }
            items(social.hits, key = { it.uid }) { hit ->
                val alreadyFriend = social.isFriend(hit.uid)
                PersonRow(
                    name = hit.name,
                    actionLabel = if (alreadyFriend) "Arkadaş" else "Ekle",
                    enabled = !alreadyFriend,
                    onAction = { social.addFriend(hit) }
                )
            }
        }
        item { SectionTitle("Arkadaşların") }
        if (social.friends.isEmpty()) {
            item {
                Text(
                    "Henüz arkadaş yok. Yukarıdan isim arayıp ekleyebilirsiniz.",
                    color = AxionGray,
                    fontSize = 13.sp
                )
            }
        }
        items(social.friends, key = { it.uid }) { friend ->
            PersonRow(
                name = friend.name,
                actionLabel = "Mesaj",
                enabled = true,
                onAction = { social.openChat(friend) }
            )
        }
    }
}

@Composable
private fun ColumnScope.FriendChat(social: SocialViewModel, friend: SocialRepository.Friend) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(social.messages.size) {
        if (social.messages.isNotEmpty()) listState.animateScrollToItem(social.messages.size - 1)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { social.closeChat() }) {
            Icon(Icons.Filled.ArrowBack, contentDescription = "Geri", tint = AxionWhite)
        }
        Text(friend.name, color = AxionWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(social.messages, key = { it.id }) { msg ->
            MessageBubble(msg)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AxionBubble, RoundedCornerShape(28.dp))
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("Mesaj yazın", color = AxionGray) },
            maxLines = 4,
            colors = fieldColors()
        )
        IconButton(
            onClick = {
                social.send(input)
                input = ""
            },
            enabled = input.isNotBlank()
        ) {
            Icon(
                Icons.Filled.Send,
                contentDescription = "Gönder",
                tint = if (input.isNotBlank()) AxionWhite else AxionGray
            )
        }
    }
}

@Composable
private fun MessageBubble(msg: SocialRepository.Msg) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.fromMe) Arrangement.End else Arrangement.Start
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 280.dp)
                .background(if (msg.fromMe) AxionBubble else AxionSurface, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Text(msg.text, color = AxionWhite)
        }
    }
}

@Composable
private fun PersonRow(name: String, actionLabel: String, enabled: Boolean, onAction: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AxionSurface, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, color = AxionWhite, fontSize = 16.sp, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction, enabled = enabled) {
            Text(actionLabel, color = if (enabled) AxionWhite else AxionGray)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = AxionGray, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun fieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = AxionBubble,
    unfocusedContainerColor = AxionBubble,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    cursorColor = AxionWhite,
    focusedTextColor = AxionWhite,
    unfocusedTextColor = AxionWhite
)
