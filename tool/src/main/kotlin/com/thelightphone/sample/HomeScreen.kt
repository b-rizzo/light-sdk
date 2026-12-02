package com.thelightphone.sample

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.telephony.SmsManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

data class SmsThread(val address: String, val body: String)

class HomeScreen : LightScreen() {
    override val viewModelClass = HomeScreenViewModel::class.java
    override fun createViewModel() = HomeScreenViewModel()

    @Composable
    override fun Content() {
        val context = LocalContext.current
        var hasPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
                    PackageManager.PERMISSION_GRANTED
            )
        }
        val launcher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { perms ->
            hasPermission = perms[Manifest.permission.READ_SMS] == true
        }

        var selectedAddress by remember { mutableStateOf<String?>(null) }
        var newNumber by remember { mutableStateOf("") }
        var draftText by remember { mutableStateOf("") }
        var threads by remember { mutableStateOf(listOf<SmsThread>()) }

        LaunchedEffect(hasPermission, selectedAddress) {
            if (hasPermission) {
                threads = loadRecentSms(context)
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .systemBarsPadding(),
            color = Color.Black,
            contentColor = Color.White
        ) {
            if (!hasPermission) {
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
                                    Manifest.permission.RECEIVE_SMS
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        )
                    ) {
                        Text("ALLOW SMS ACCESS")
                    }
                }
            } else if (selectedAddress == null) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Text("MESSAGES", fontSize = 22.sp, fontWeight = FontWeight.Bold)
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
                        items(threads) { item ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedAddress = item.address }
                                    .padding(vertical = 12.dp)
                            ) {
                                Text(item.address, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                Text(item.body, maxLines = 1, color = Color.LightGray, fontSize = 14.sp)
                            }
                            HorizontalDivider(color = Color.DarkGray, thickness = 1.dp)
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "< BACK",
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { selectedAddress = null }.padding(8.dp)
                        )
                        Text(selectedAddress ?: "", fontWeight = FontWeight.Bold)
                    }
                    HorizontalDivider(color = Color.White, thickness = 1.dp, modifier = Modifier.padding(vertical = 8.dp))
                    val chatMessages = threads.filter { it.address == selectedAddress }.reversed()
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        items(chatMessages) { msg ->
                            Text(
                                text = msg.body,
                                modifier = Modifier.padding(vertical = 8.dp),
                                fontSize = 16.sp
                            )
                            HorizontalDivider(color = Color.DarkGray, thickness = 1.dp)
                        }
                    }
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
                                    context.getSystemService(SmsManager::class.java)
                                        ?.sendTextMessage(target, null, draftText, null, null)
                                    draftText = ""
                                    threads = loadRecentSms(context)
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
}

private fun loadRecentSms(context: Context): List<SmsThread> {
    val list = mutableListOf<SmsThread>()
    val cursor = context.contentResolver.query(
        Telephony.Sms.CONTENT_URI,
        arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY),
        null,
        null,
        "${Telephony.Sms.DATE} DESC LIMIT 50"
    )
    cursor?.use {
        val addrIdx = it.getColumnIndex(Telephony.Sms.ADDRESS)
        val bodyIdx = it.getColumnIndex(Telephony.Sms.BODY)
        while (it.moveToNext()) {
            val addr = it.getString(addrIdx) ?: "Unknown"
            val body = it.getString(bodyIdx) ?: ""
            list.add(SmsThread(addr, body))
        }
    }
    return list
}
