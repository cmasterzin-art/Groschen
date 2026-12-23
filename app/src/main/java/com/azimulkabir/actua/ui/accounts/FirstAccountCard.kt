package com.azimulkabir.actua.ui.accounts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.azimulkabir.actua.ui.components.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.azimulkabir.actua.R
import com.azimulkabir.actua.ui.components.ActuaCardDivider
import com.azimulkabir.actua.ui.components.ActuaListRow
import com.azimulkabir.actua.ui.components.ActuaSectionCard
import com.azimulkabir.actua.ui.theme.Spacing

@Composable
internal fun FirstAccountCard(onManual: () -> Unit, onPluggy: () -> Unit) {
    ActuaSectionCard {
        Column {
            Text(stringResource(R.string.account_first_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.lg))
            AccountChoice(Icons.Outlined.AccountBalanceWallet, stringResource(R.string.account_manual),
                stringResource(R.string.account_manual_hint), onManual)
            ActuaCardDivider()
            AccountChoice(Icons.Outlined.AccountBalance, stringResource(R.string.account_connect_pluggy),
                stringResource(R.string.account_pluggy_hint), onPluggy)
        }
    }
}

@Composable
private fun AccountChoice(icon: ImageVector, title: String, hint: String, onClick: () -> Unit) {
    ActuaListRow(
        leading = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(title, style = MaterialTheme.typography.titleMedium) },
        subtitle = { Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailing = { Icon(Icons.Outlined.ChevronRight, contentDescription = null) },
        onClick = onClick,
    )
}
