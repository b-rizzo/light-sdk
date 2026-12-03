package com.thelightphone.sample

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.text.format.DateUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SmsMessageItem(
    val address: String,
    val displayName: String,
    val body: String,
    val isSent: Boolean,
    val timestamp: Long
)

class HomeScreen : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LightSmsApp()
        }
    }
}

@Composable
fun LightSmsApp() {
    val context = LocalContext.current
    var hasSmsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasContactsPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasSmsPermission = perms[Manifest.permission.READ_SMS] == true
        hasContactsPermission = perms[Manifest.permission.READ_CONTACTS] == true
    }

    var selectedAddress by remember { mutableStateOf<String?>(null) }
    var newNumber by remember { mutableStateOf("") }
    var draftText by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf<SmsMessageItem>()) }

    LaunchedEffect(hasSmsPermission, hasContactsPermission, selectedAddress) {
        if (hasSmsPermission) {
            messages = loadRecentSms(context, hasContactsPermission)
        }
    }

    val conversationPreviews = remember(messages) {
        messages.distinctBy { it.address }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .systemBarsPadding(),
        color = Color.Black,
        contentColor = Color.White
    ) {
        if (!hasSmsPermission) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("MESSAGES", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        launcher.launch(
                            arrayOf(
                                Manifest.permission.READ_SMS,
                                Manifest.permission.SEND_SMS,
                                Manifest.permission.RECEIVE_SMS,
                                Manifest.permission.READ_CONTACTS
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color.Black
                    )
                ) {
                    Text("ALLOW SMS & CONTACTS")
                }
            }
        } else if (selectedAddress == null) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("MESSAGES", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    if (!hasContactsPermission) {
                        Text(
                            "+ CONTACTS",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable {
                                    launcher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                                }
                                .padding(4.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = newNumber,
                        onValueChange = { newNumber = it },
                        placeholder = { Text("Phone number", color = Color.Gray) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { if (newNumber.isNotBlank()) selectedAddress = newNumber },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("OPEN")
                    }
                }
                HorizontalDivider(color = Color.White, thickness = 1.dp, modifier = Modifier.padding(vertical = 12.dp))
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(conversationPreviews) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedAddress = item.address }
                                .padding(vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.displayName, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text(
                                    text = formatLightTimestamp(item.timestamp),
                                    fontSize = 12.sp,
                                    color = Color.Gray
                                )
                            }
                            val prefix = if (item.isSent) "You: " else ""
                            Text(prefix + item.body, maxLines = 1, color = Color.LightGray, fontSize = 14.sp)
                        }
                        HorizontalDivider(color = Color.DarkGray, thickness = 1.dp)
                    }
                }
            }
        } else {
            val activeHeader = messages.firstOrNull { it.address == selectedAddress }?.displayName
                ?: selectedAddress.orEmpty()
            val chatMessages = messages.filter { it.address == selectedAddress }.reversed()
            val listState = rememberLazyListState()

            LaunchedEffect(chatMessages.size) {
                if (chatMessages.isNotEmpty()) {
                    listState.scrollToItem(chatMessages.size - 1)
                }
            }

            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "< BACK",
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { selectedAddress = null }.padding(8.dp)
                    )
                    Text(activeHeader, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                HorizontalDivider(color = Color.White, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))

                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(chatMessages) { msg ->
                        val senderLabel = if (msg.isSent) "YOU" else activeHeader.uppercase()
                        val timeLabel = formatLightTimestamp(msg.timestamp)

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (msg.isSent) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(0.8f),
                                horizontalAlignment = if (msg.isSent) Alignment.End else Alignment.Start
                            ) {
                                Text(
                                    text = if (msg.isSent) "$timeLabel  ·  $senderLabel" else "$senderLabel  ·  $timeLabel",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Gray,
                                    textAlign = if (msg.isSent) TextAlign.End else TextAlign.Start
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = msg.body,
                                    fontSize = 16.sp,
                                    color = Color.White,
                                    textAlign = if (msg.isSent) TextAlign.End else TextAlign.Start
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it },
                        placeholder = { Text("Type message...", color = Color.Gray) },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val target = selectedAddress
                            if (!target.isNullOrBlank() && draftText.isNotBlank()) {
                                val textToSend = draftText
                                context.getSystemService(SmsManager::class.java)
                                    ?.sendTextMessage(target, null, textToSend, null, null)
                                draftText = ""
                                messages = listOf(
                                    SmsMessageItem(
                                        address = target,
                                        displayName = activeHeader,
                                        body = textToSend,
                                        isSent = true,
                                        timestamp = System.currentTimeMillis()
                                    )
                                ) + messages
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("SEND")
                    }
                }
            }
        }
    }
}

private fun formatLightTimestamp(millis: Long): String {
    if (millis <= 0L) return ""
    val pattern = if (DateUtils.isToday(millis)) "h:mm a" else "MMM d, h:mm a"
    return SimpleDateFormat(pattern, Locale.getDefault()).format(Date(millis))
}

private fun resolveContactName(
    context: Context,
    phoneNumber: String,
    cache: MutableMap<String, String>
): String {
    if (phoneNumber.isBlank() || phoneNumber == "Unknown") return phoneNumber
    cache[phoneNumber]?.let { return it }

    var resolved = phoneNumber
    try {
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        context.contentResolver.query(
            uri,
            arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val name = cursor.getString(0)
                if (!name.isNullOrBlank()) {
                    resolved = name
                }
            }
        }
    } catch (_: Exception) {
    }

    cache[phoneNumber] = resolved
    return resolved
}

private fun loadRecentSms(context: Context, canReadContacts: Boolean): List<SmsMessageItem> {
    val list = mutableListOf<SmsMessageItem>()
    val nameCache = mutableMapOf<String, String>()
    val cursor = context.contentResolver.query(
        Telephony.Sms.CONTENT_URI,
        arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.TYPE, Telephony.Sms.DATE),
        null,
        null,
        "${Telephony.Sms.DATE} DESC LIMIT 150"
    )
    cursor?.use {
        val addrIdx = it.getColumnIndex(Telephony.Sms.ADDRESS)
        val bodyIdx = it.getColumnIndex(Telephony.Sms.BODY)
        val typeIdx = it.getColumnIndex(Telephony.Sms.TYPE)
        val dateIdx = it.getColumnIndex(Telephony.Sms.DATE)
        while (it.moveToNext()) {
            val addr = it.getString(addrIdx) ?: "Unknown"
            val body = it.getString(bodyIdx) ?: ""
            val type = it.getInt(typeIdx)
            val date = it.getLong(dateIdx)
            val isSent = type != Telephony.Sms.MESSAGE_TYPE_INBOX
            val display = if (canReadContacts) resolveContactName(context, addr, nameCache) else addr
            list.add(SmsMessageItem(addr, display, body, isSent, date))
        }
    }
    return list
}
