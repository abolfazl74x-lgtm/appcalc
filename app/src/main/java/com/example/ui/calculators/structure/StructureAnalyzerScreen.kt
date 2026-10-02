package com.example.ui.calculators.structure

import androidx.compose.material.icons.outlined.Info
import com.example.ui.components.*
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import com.example.ui.components.ShareAction
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.BackgroundLight
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.TextDark

class WebAppInterface(private val viewModel: StructureAnalyzerViewModel) {
    @JavascriptInterface
    fun receiveSmiles(smiles: String) {
        viewModel.analyzeSmiles(smiles)
    }
}

class AndroidBridge(private val context: Context) {
    @JavascriptInterface
    fun saveStructure(smiles: String) {
        CoroutineScope(Dispatchers.Main).launch {
            if (smiles.isBlank()) {
                Toast.makeText(context, "No structure drawn!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Saved SMILES: $smiles", Toast.LENGTH_LONG).show()
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StructureAnalyzerScreen(
    viewModel: StructureAnalyzerViewModel,
    onBack: () -> Unit
) {
    val smiles by viewModel.smiles.collectAsStateWithLifecycle()
    val iupacName by viewModel.iupacName.collectAsStateWithLifecycle()
    val molecularWeight by viewModel.molecularWeight.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

        var showTheorySheet by remember { mutableStateOf(false) }

    if (showTheorySheet) {
        @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
        androidx.compose.material3.ModalBottomSheet(onDismissRequest = { showTheorySheet = false }) {
            StructureTheoryContent()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Structure Analyzer (JSME)") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        containerColor = BackgroundLight
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Top Section (JSME Editor) - Takes top half of the screen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.5f)
                    .background(Color.White)
            ) {
                AndroidView(
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true

                            // Strict file access permissions for loading assets
                            settings.allowFileAccess = true
                            @Suppress("DEPRECATION")
                            settings.allowFileAccessFromFileURLs = true
                            @Suppress("DEPRECATION")
                            settings.allowUniversalAccessFromFileURLs = true
                            settings.allowContentAccess = true
                            settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
                            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            
                            // Attach Javascript interface
                            addJavascriptInterface(WebAppInterface(viewModel), "Android")
                            addJavascriptInterface(AndroidBridge(context), "AndroidBridge")
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                                    return true
                                }
                            }
                            
                            // Assign the created WebView to webViewRef
                            webViewRef = this
                            // Load JSME directly from Android assets
                            loadUrl("file:///android_asset/editor.html")
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { webViewRef?.evaluateJavascript("extractSmiles();", null) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple)
                ) {
                    Text("Analyze Structure", fontWeight = FontWeight.Bold)
                }
                
                Button(
                    onClick = { webViewRef?.evaluateJavascript("sendSmilesToAndroid();", null) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Text("Save Structure", fontWeight = FontWeight.Bold)
                }
            }

            // Bottom Section (Results) - Takes bottom half of the screen
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.5f)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PubChem Analysis Results",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryPurple
                            )
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = PrimaryPurple,
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                        
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        if (smiles.isBlank()) {
                            Text(
                                text = "Draw a structure in JSME and click 'Analyze Structure' to fetch data.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextDark.copy(alpha = 0.7f),
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        } else {
                            ResultRow(label = "Generated SMILES", value = smiles)
                            
                            if (molecularWeight.isNotBlank()) {
                                ResultRow(label = "Molecular Weight", value = molecularWeight)
                            }
                            
                            if (iupacName.isNotBlank()) {
                                ResultRow(label = "IUPAC Name", value = iupacName)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ResultRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = PrimaryPurple
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = TextDark,
            modifier = Modifier.padding(top = 2.dp)
        )
    }

}
