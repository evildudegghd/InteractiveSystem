package com.lagersystem.interactivesystem.ui.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun IservLoginDialog(
    onDismiss: () -> Unit,
    onSuccess: (String, String, String) -> Unit
) {
    var domainInput by remember { mutableStateOf("") }
    var userInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mit IServ anmelden (SSO)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Geben Sie Ihre IServ-Schuldomain (z.B. gymnasium-musterstadt.iserv.de) und Ihre IServ-Zugangsdaten ein.", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = domainInput,
                    onValueChange = { domainInput = it },
                    label = { Text("IServ Domain (z.B. schule.iserv.de)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = userInput,
                    onValueChange = { userInput = it },
                    label = { Text("IServ Benutzername") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = passInput,
                    onValueChange = { passInput = it },
                    label = { Text("IServ Passwort") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = domainInput.isNotBlank() && userInput.isNotBlank() && passInput.isNotBlank(),
                onClick = {
                    val cleanDomain = domainInput.trim().removePrefix("http://").removePrefix("https://").substringBefore("/")
                    onSuccess(cleanDomain, userInput.trim(), passInput)
                }
            ) {
                Text("Mit IServ verbinden")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Abbrechen") }
        }
    )
}
