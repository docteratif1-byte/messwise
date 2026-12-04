package com.kodawick.messwise.ui.bills

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.kodawick.messwise.R
import com.kodawick.messwise.core.RaastQr
import com.kodawick.messwise.data.Graph
import com.kodawick.messwise.data.model.PayAccount
import com.kodawick.messwise.export.Share
import com.kodawick.messwise.ui.common.AppScreen
import com.kodawick.messwise.ui.common.ChoiceRow
import com.kodawick.messwise.ui.common.ConfirmDialog
import com.kodawick.messwise.ui.common.EmptyState
import com.kodawick.messwise.ui.common.Hint
import com.kodawick.messwise.ui.common.Loaded
import com.kodawick.messwise.ui.common.PrimaryButton
import com.kodawick.messwise.ui.common.ScrollColumn
import com.kodawick.messwise.ui.common.SecondaryButton
import com.kodawick.messwise.ui.common.SectionCard
import com.kodawick.messwise.ui.common.SmallLabel
import com.kodawick.messwise.ui.common.TextInput
import com.kodawick.messwise.ui.common.money
import com.kodawick.messwise.ui.common.rememberAction
import com.kodawick.messwise.ui.common.rememberLoad
import com.kodawick.messwise.ui.places.qrBitmap
import com.kodawick.messwise.ui.theme.Brand

/*
 * Pay bill (Atif, 4 Dec 2026). The Canteen Manager saves where members pay. On the Pay screen a member copies the
 * account, opens their own bank or wallet app (chosen once), pays there, then sends the receipt as before; the
 * manager confirms. A bank account also gets a Raast QR that any bank app scans. MessWise never moves money.
 */

// ---------------------------------------------------------------- where to pay (list and editing)

@Composable
fun PayAccountsScreen(placeId: String, onBack: () -> Unit) {
    val h = rememberLoad("payaccounts", placeId) { Graph.repo.payAccounts(placeId) }
    var editing by remember { mutableStateOf<PayAccount?>(null) }
    var adding by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<PayAccount?>(null) }
    var qrFor by remember { mutableStateOf<PayAccount?>(null) }
    val action = rememberAction()
    AppScreen(stringResource(R.string.where_to_pay), onBack = onBack) { pad ->
        Loaded(h) { pa ->
            ScrollColumn(pad) {
                Hint(stringResource(if (pa.canEdit) R.string.pay_accounts_manager_hint else R.string.where_to_pay_hint))
                if (pa.items.isEmpty()) EmptyState(Icons.Filled.AccountBalance, stringResource(R.string.no_pay_accounts_title),
                    stringResource(if (pa.canEdit) R.string.pay_accounts_manager_hint else R.string.no_pay_accounts))
                pa.items.forEach { a ->
                    PayAccountCard(a, onQr = if (a.kind == "bank") ({ qrFor = a }) else null,
                        trailing = if (pa.canEdit) ({
                            Row {
                                IconButton(onClick = { editing = a }) { Icon(Icons.Filled.Edit, stringResource(R.string.edit)) }
                                IconButton(onClick = { removing = a }) { Icon(Icons.Filled.Delete, stringResource(R.string.remove)) }
                            }
                        }) else null)
                }
                if (pa.canEdit && pa.items.size < 4) PrimaryButton(stringResource(R.string.add_pay_account), icon = Icons.Filled.Add,
                    onClick = { adding = true }, modifier = Modifier.testTag("add_pay_account"))
            }
            if (adding || editing != null) PayAccountDialog(editing, onDismiss = { adding = false; editing = null }) { kind, title, bank, iban, number ->
                action.run(success = null) {
                    h.data = Graph.repo.payAccountSave(placeId, editing?.id, kind, title, bank, iban, number)
                    adding = false; editing = null
                }
            }
            removing?.let { a ->
                ConfirmDialog(stringResource(R.string.remove_pay_account_q), stringResource(R.string.remove_pay_account_body), stringResource(R.string.remove),
                    danger = true, onDismiss = { removing = null }, onConfirm = { action.run { h.data = Graph.repo.payAccountRemove(a.id) } })
            }
            qrFor?.let { RaastQrDialog(it, null, onDismiss = { qrFor = null }) }
        }
    }
}

@Composable
private fun PayAccountDialog(existing: PayAccount?, onDismiss: () -> Unit, onSave: (String, String, String, String?, String?) -> Unit) {
    var kind by rememberSaveable { mutableStateOf(existing?.kind ?: "bank") }
    var title by rememberSaveable { mutableStateOf(existing?.title ?: "") }
    var bank by rememberSaveable { mutableStateOf(existing?.bank ?: "") }
    var iban by rememberSaveable { mutableStateOf(existing?.iban?.let { RaastQr.groupIban(it) } ?: "") }
    var number by rememberSaveable { mutableStateOf(existing?.number ?: "") }
    val ibanGood = RaastQr.ibanOk(iban)
    val numberGood = RaastQr.mobile(number) != null
    val ok = title.trim().length >= 2 && if (kind == "bank") ibanGood && (number.isBlank() || numberGood) else numberGood
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.add_pay_account else R.string.edit_pay_account)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 520.dp)) {
                ChoiceRow(listOf("bank" to stringResource(R.string.pay_kind_bank), "easypaisa" to "Easypaisa", "jazzcash" to "JazzCash"), kind, { kind = it })
                TextInput(title, { title = it.take(60) }, stringResource(R.string.account_holder))
                if (kind == "bank") {
                    TextInput(bank, { bank = it.take(40) }, stringResource(R.string.bank_name))
                    TextInput(iban, { iban = it.take(34) }, stringResource(R.string.iban), isError = iban.isNotBlank() && !ibanGood,
                        supporting = stringResource(if (iban.isNotBlank() && !ibanGood) R.string.iban_invalid else R.string.iban_hint))
                    TextInput(number, { number = it.take(16) }, stringResource(R.string.raast_id_optional), keyboard = androidx.compose.ui.text.input.KeyboardType.Phone,
                        isError = number.isNotBlank() && !numberGood, supporting = stringResource(R.string.raast_id_hint))
                } else {
                    TextInput(number, { number = it.take(16) }, stringResource(R.string.wallet_number), keyboard = androidx.compose.ui.text.input.KeyboardType.Phone,
                        isError = number.isNotBlank() && !numberGood, supporting = stringResource(R.string.mobile_hint))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(kind, title.trim(), bank.trim(), if (kind == "bank") RaastQr.cleanIban(iban) else null,
                    RaastQr.mobile(number))
            }, enabled = ok, modifier = Modifier.testTag("save_pay_account")) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

// ---------------------------------------------------------------- one account, with copy buttons

fun payKindLabel(ctx: Context, kind: String) = when (kind) {
    "easypaisa" -> "Easypaisa"
    "jazzcash" -> "JazzCash"
    else -> ctx.getString(R.string.pay_kind_bank)
}

/** What a member types or pastes in their app: the IBAN for a bank account, otherwise the mobile account number. */
fun PayAccount.payTo(): String = if (kind == "bank") RaastQr.cleanIban(iban ?: "") else number ?: ""

@Composable
fun PayAccountCard(a: PayAccount, onQr: (() -> Unit)? = null, onCopyAndOpen: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    val ctx = LocalContext.current
    SectionCard(payKindLabel(ctx, a.kind) + if (a.kind == "bank" && a.bank.isNotBlank()) " · " + a.bank else "", trailing = trailing) {
        Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (a.kind == "bank") {
            CopyLine(stringResource(R.string.iban), RaastQr.groupIban(a.iban ?: ""), a.payTo())
            a.number?.let { CopyLine(stringResource(R.string.raast_id), it, it) }
        } else a.number?.let { CopyLine(stringResource(R.string.wallet_number), it, it) }
        if (onQr != null || onCopyAndOpen != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onQr != null) SecondaryButton(stringResource(R.string.raast_qr), icon = Icons.Filled.QrCode2, modifier = Modifier.weight(1f), onClick = onQr)
            if (onCopyAndOpen != null) SecondaryButton(stringResource(R.string.copy_and_open), icon = Icons.AutoMirrored.Filled.OpenInNew,
                modifier = Modifier.weight(1.3f), onClick = onCopyAndOpen)
        }
    }
}

@Composable
private fun CopyLine(label: String, shown: String, copied: String) {
    val ctx = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            SmallLabel(label)
            Text(shown, style = MaterialTheme.typography.bodyLarge, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
        }
        IconButton(onClick = { copyText(ctx, label, copied) }) { Icon(Icons.Filled.ContentCopy, stringResource(R.string.copy), tint = MaterialTheme.colorScheme.primary) }
    }
}

fun copyText(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
    Toast.makeText(ctx, ctx.getString(R.string.copied_x, label), Toast.LENGTH_SHORT).show()
}

// ---------------------------------------------------------------- Raast QR

/** The account's Raast QR, in black on white so every bank app reads it. [amountPaisa]: shown for the payer to type. */
@Composable
fun RaastQrDialog(a: PayAccount, amountPaisa: Long?, onDismiss: () -> Unit, body: String? = null) {
    val ctx = LocalContext.current
    val code = remember(a.iban) { runCatching { RaastQr.p2p(a.iban ?: "") }.getOrNull() }
    val bmp = remember(code) { code?.let { qrBitmap(it, 720, ink = android.graphics.Color.BLACK) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.raast_qr_title)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (bmp != null) Image(bmp.asImageBitmap(), stringResource(R.string.raast_qr), Modifier.size(240.dp)
                    .background(Color.White, RoundedCornerShape(16.dp)).padding(10.dp))
                Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (a.bank.isNotBlank()) SmallLabel(a.bank)
                Text(RaastQr.groupIban(a.iban ?: ""), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                if (amountPaisa != null && amountPaisa > 0) Text(money(amountPaisa), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = Brand.Amber)
                Text(body ?: if (amountPaisa != null && amountPaisa > 0) stringResource(R.string.raast_qr_body, money(amountPaisa)) else stringResource(R.string.raast_qr_body_any),
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
        dismissButton = {
            if (bmp != null) TextButton(onClick = { saveQr(ctx, bmp, "Raast-QR-" + a.title) }) { Text(stringResource(R.string.save_to_gallery)) }
        },
    )
}

private fun saveQr(ctx: Context, bmp: Bitmap, name: String) {
    val bytes = java.io.ByteArrayOutputStream().also { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    val file = Share.safeName(name) + ".png"
    if (Build.VERSION.SDK_INT >= 29) {
        try {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/MessWise")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("no uri")
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
            Toast.makeText(ctx, ctx.getString(R.string.saved_to_gallery), Toast.LENGTH_SHORT).show()
            return
        } catch (_: Exception) { /* fall back to sharing */ }
    }
    Share.send(ctx, file, bytes, "image/png")
}

// ---------------------------------------------------------------- the member's own bank or wallet app

private data class AppEntry(val pkg: String, val label: String, val icon: ImageBitmap?)

private val PAY_WORDS = listOf("bank", "pay", "cash", "wallet", "raast", "easypaisa", "jazz", "konnect", "meezan", "hbl", "ubl", "mcb",
    "alfalah", "allied", "askari", "faysal", "habib", "nbp", "sadapay", "nayapay", "zindigi", "digi", "mobilink", "telenor", "js ")

private fun launcherApps(ctx: Context): List<AppEntry> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val found = if (Build.VERSION.SDK_INT >= 33) pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
    else @Suppress("DEPRECATION") pm.queryIntentActivities(intent, 0)
    fun payLike(label: String, pkg: String) = PAY_WORDS.any { label.lowercase().contains(it) || pkg.lowercase().contains(it.trim()) }
    return found.map { r ->
        val label = r.loadLabel(pm).toString()
        AppEntry(r.activityInfo.packageName, label, runCatching { r.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull())
    }.filter { it.pkg != ctx.packageName }.distinctBy { it.pkg }
        .sortedWith(compareByDescending<AppEntry> { payLike(it.label, it.pkg) }.thenBy { it.label.lowercase() })
}

private fun appLabel(ctx: Context, pkg: String): String? = try {
    ctx.packageManager.getApplicationLabel(ctx.packageManager.getApplicationInfo(pkg, 0)).toString()
} catch (_: Exception) { null }

private fun openApp(ctx: Context, pkg: String): Boolean {
    val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
    return try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (_: Exception) { false }
}

/** State for opening the member's chosen app: opens it straight away, or asks once which app to use. */
class PayAppOpener(private val ctx: Context, private val ask: () -> Unit) {
    fun open() {
        val pkg = Graph.prefs.payApp
        if (pkg == null || !openApp(ctx, pkg)) { Graph.prefs.payApp = null; ask() }
    }
}

@Composable
fun rememberPayAppOpener(): Pair<PayAppOpener, @Composable () -> Unit> {
    val ctx = LocalContext.current
    var choosing by remember { mutableStateOf(false) }
    val opener = remember { PayAppOpener(ctx) { choosing = true } }
    val dialog: @Composable () -> Unit = {
        if (choosing) PayAppPicker(onDismiss = { choosing = false }) { pkg ->
            choosing = false
            Graph.prefs.payApp = pkg
            openApp(ctx, pkg)
        }
    }
    return opener to dialog
}

/** "Open my bank or wallet app" with the chosen app's name, and "Change app". */
@Composable
fun PayAppButton(onOpen: () -> Unit, onChange: () -> Unit) {
    val ctx = LocalContext.current
    val chosen = Graph.prefs.payApp?.let { appLabel(ctx, it) }
    SecondaryButton(if (chosen != null) stringResource(R.string.open_x, chosen) else stringResource(R.string.open_pay_app),
        icon = Icons.Filled.PhoneAndroid, onClick = onOpen, modifier = Modifier.testTag("open_pay_app"))
    if (chosen != null) TextButton(onClick = onChange) { Text(stringResource(R.string.change_app)) }
}

@Composable
private fun PayAppPicker(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val ctx = LocalContext.current
    val apps = remember { launcherApps(ctx) }
    var q by remember { mutableStateOf("") }
    val shown = apps.filter { q.isBlank() || it.label.contains(q.trim(), ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_pay_app)) },
        text = {
            Column {
                TextInput(q, { q = it }, stringResource(R.string.search_apps))
                Spacer(Modifier.size(8.dp))
                LazyColumn(Modifier.heightIn(max = 380.dp)) {
                    items(shown, key = { it.pkg }) { app ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(app.pkg) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (app.icon != null) Image(app.icon, null, Modifier.size(36.dp)) else Spacer(Modifier.size(36.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, style = MaterialTheme.typography.bodyLarge)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
