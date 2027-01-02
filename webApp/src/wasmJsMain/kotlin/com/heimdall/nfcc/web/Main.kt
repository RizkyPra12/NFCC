package com.heimdall.nfcc.web

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import com.heimdall.nfcc.ui.components.MarkdownMathText
import com.heimdall.nfcc.ui.theme.NFCCTheme
import kotlinx.browser.document

private val PREVIEW_MARKDOWN = """
# NFCC Multiplatform Preview

Render bersama dari `:shared` (`commonMain`) menggunakan palet **Sage**.

| Target | Status | Catatan |
| :--- | :---: | ---: |
| Android | Aktif | `:app` tidak disentuh |
| Desktop (JVM) | Wave 0 | Compose Desktop |
| Web (Wasm) | Wave 0 | Compose Wasm |

Rumus Euler: ${'$'}${'$'}e^{i\pi} + 1 = 0${'$'}${'$'}

Pesan tersembunyi: ||Halo dari Heimdall NFCC Multiplatform!||

```kotlin
fun greet(target: String) = "NFCC on ${'$'}target"
```
"""

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport(document.body!!) {
        WebPreviewApp()
    }
}

@Composable
private fun WebPreviewApp() {
    NFCCTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "NFCC · Web (Wasm)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                MarkdownMathText(
                    markdown = PREVIEW_MARKDOWN.trim(),
                    textColor = MaterialTheme.colorScheme.onBackground,
                    accentColor = MaterialTheme.colorScheme.primary,
                    codeBgColor = MaterialTheme.colorScheme.surfaceContainer,
                    onLinkClick = {},
                    onCopyCode = {}
                )
            }
        }
    }
}
