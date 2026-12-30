package com.meowvoice.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meowvoice.app.R

/** アプリに使っているもの。足したらここにも足す。[files] は assets/licenses */
private class License(val title: String, val about: String, val files: List<String>)

private val licenses = listOf(
    License("Gen Interface JP", "フォント。SIL Open Font License 1.1", listOf("GenInterfaceJP-OFL.txt")),
    License(
        "AndroidX・Jetpack Compose・Kotlin・Material アイコンなど",
        "ライブラリとアイコン。Apache License 2.0",
        listOf("Apache-2.0.txt"),
    ),
)

@Composable
fun LicensesScreen(onClose: () -> Unit) {
    val c = LocalColors.current
    val assets = LocalContext.current.assets
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader(stringResource(R.string.licenses), onClose)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            for (license in licenses) {
                val body = remember(license) {
                    license.files.joinToString("\n\n") { name ->
                        assets.open("licenses/$name").bufferedReader().use { it.readText() }.trim('\n')
                    }
                }
                Text(
                    license.title,
                    color = c.accent,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 8.dp),
                )
                SelectionContainer {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card).padding(16.dp)) {
                        Text(license.about, color = c.text, fontSize = 13.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(body, color = c.textSub, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
