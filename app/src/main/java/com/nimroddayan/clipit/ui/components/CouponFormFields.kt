package com.nimroddayan.clipit.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.UriHandler
import com.nimroddayan.clipit.data.model.normalizeLink

/** An amount of money in the Add and Edit forms. */
@Composable
fun AmountField(value: String, onValueChange: (String) -> Unit, label: String) {
    OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            leadingIcon = { Icon(Icons.Default.AttachMoney, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
    )
}

/** A coupon can have a code, a link, or both, so each has its own field. */
@Composable
fun RedemptionFields(
        code: String,
        onCodeChange: (String) -> Unit,
        link: String,
        onLinkChange: (String) -> Unit,
) {
    OutlinedTextField(
            value = code,
            onValueChange = onCodeChange,
            label = { Text("Redeem code (optional)") },
            leadingIcon = { Icon(Icons.Default.QrCode, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
            value = link,
            onValueChange = onLinkChange,
            label = { Text("Redemption link (optional)") },
            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth()
    )
}

/** Opens a saved link. False if there is nothing on the phone that can open it. */
fun UriHandler.openLink(link: String): Boolean {
    val target = normalizeLink(link) ?: return false
    return runCatching { openUri(target) }.isSuccess
}
