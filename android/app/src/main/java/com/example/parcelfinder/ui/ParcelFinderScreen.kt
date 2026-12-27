package com.example.parcelfinder.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.parcelfinder.BuildConfig
import com.example.parcelfinder.LocateResult
import com.example.parcelfinder.MainViewModel
import com.example.parcelfinder.R
import com.example.parcelfinder.UiState
import com.example.parcelfinder.formatPickupCodeInput

/** 主屏幕：单页面应用，无自绘返回按钮，返回完全交给系统手势。 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun ParcelFinderScreen() {
    val context = LocalContext.current
    val vm: MainViewModel = viewModel(factory = MainViewModel.factory(context))
    val uiState by vm.uiState.collectAsState()
    val engineLabel by vm.engineLabel.collectAsState()

    // 取件码单输入框：数字键盘输数字，框下方「-」按钮补横杠（不收起键盘）
    var codeInput by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(codeFieldValue("")) }
    val codeFocus = remember { FocusRequester() }

    val codeText = codeInput.text

    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var serverUrlInput by remember { mutableStateOf("") }

    // 拍照：用系统相机，返回由系统手势处理，不自绘返回按钮
    val takePicture = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && photoUri != null) {
            photoBitmap = uriToBitmap(context, photoUri!!)
        }
    }

    // 上传图片：系统照片选择器，选完立即进入自动识别
    val pickImage = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            uriToBitmap(context, uri)?.let { photoBitmap = it }
        }
    }
    val launchPickImage = {
        pickImage.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // 拍照/选图完成、或取件码输入完整的瞬间自动开始识别，不再需要手动点开始
    LaunchedEffect(photoBitmap, codeText) {
        val bmp = photoBitmap
        if (bmp != null && PickupCodeRegex.matches(codeText)) {
            vm.locate(codeText, bmp)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
                // 注意：不设置 navigationIcon（无自绘返回按钮），遵循系统返回手势
                actions = {
                    IconButton(onClick = { showAbout = true }) {
                        Icon(Icons.Default.Person, contentDescription = "关于")
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "设置云端服务器")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            // 引擎状态条
            EngineBanner(engineLabel)

            // 取件码输入：单输入框 + 框下方「-」按钮补横杠（点击不收起键盘）
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { nv ->
                        val formatted = formatPickupCodeInput(nv.text)
                        // 文本未变时原样保留 nv（保留光标/输入法状态）；
                        // 需要补 0、截断时才重建，并用 codeFieldValue 把光标放到末尾
                        codeInput = if (formatted == nv.text) nv else codeFieldValue(formatted)
                    },
                    label = { Text("取件码") },
                    placeholder = { Text(stringResource(R.string.input_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(codeFocus),
                )
                FilledTonalButton(
                    onClick = {
                        val next = formatPickupCodeInput(codeInput.text + "-")
                        if (next != codeInput.text) codeInput = codeFieldValue(next)
                        // 按钮设置 canFocus=false 不抢焦点，再主动请求一次，确保键盘不缩下去
                        codeFocus.requestFocus()
                    },
                    enabled = codeInput.text.isNotEmpty(),
                    modifier = Modifier
                        .focusProperties { canFocus = false }
                        .height(48.dp),
                ) {
                    Text("输入横杠  -", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "货架 2 位 - 层 1 位 - 序号 4 位（如 01-2-5726）；货架只输 1 位就点「-」会自动补 0（1 → 01-）",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // 拍照预览 / 拍照按钮 / 上传图片
            PhotoSection(
                bitmap = photoBitmap,
                onTakePhoto = {
                    val uri = createPhotoUri(context)
                    photoUri = uri
                    takePicture.launch(uri)
                },
                onPickImage = launchPickImage,
            )

            // 结果区（带 Material 3 规范转场动效）
            AnimatedContent(
                targetState = uiState,
                transitionSpec = {
                    (fadeIn() + slideInVertically { it / 8 }) togetherWith fadeOut()
                },
                label = "result-transition",
            ) { state ->
                when (state) {
                    is UiState.Idle -> IdleHint()
                    is UiState.Initializing, is UiState.Analyzing -> AnalyzingCard()
                    is UiState.Success -> ResultCard(
                        result = state.result,
                        onRetake = {
                            vm.reset()
                            photoBitmap = null
                        },
                    )
                    is UiState.Error -> ErrorCard(state.message)
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    // 云端兜底服务器地址设置（可选）
    if (showSettings) {
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("云端兜底服务器") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "端侧识别不可信时才会上传照片到这里。留空则只用端侧。",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = serverUrlInput,
                        onValueChange = { serverUrlInput = it },
                        label = { Text("服务器地址") },
                        placeholder = { Text("http://你的EC2地址:8000") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setServerUrl(serverUrlInput)
                    showSettings = false
                }) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { showSettings = false }) { Text("取消") }
            },
        )
    }

    // 关于页面
    if (showAbout) {
        AboutPage(onDismiss = { showAbout = false })
    }
}

@Composable
private fun EngineBanner(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Composable
private fun PhotoSection(
    bitmap: Bitmap?,
    onTakePhoto: () -> Unit,
    onPickImage: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (bitmap != null) {
            // 点击预览图可重新从相册更换
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clickable(onClick = onPickImage),
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "货架照片，点击可更换图片",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp),
                ) {
                    Text(
                        "点击更换图片",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        } else {
            // 相机图标整个区域可点：直接打开照片选择器上传图片
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clickable(onClick = onPickImage),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = "点击上传图片",
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("点击相机图标上传图片", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "或点下方「拍照」现拍一张",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = onTakePhoto,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Default.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(if (bitmap == null) "拍照" else "重拍")
        }
        OutlinedButton(
            onClick = onPickImage,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
        ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("上传图片")
        }
    }
}

@Composable
private fun IdleHint() {
    Text(
        "输入取件码（如 01-2-5726），拍照或上传图片后会自动开始识别并框出包裹位置",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
}

@Composable
private fun AnalyzingCard() {
    Card(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator()
            Text(stringResource(R.string.analyzing), style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ResultCard(result: LocateResult, onRetake: () -> Unit) {
    var zoomBitmap by remember { mutableStateOf<Bitmap?>(null) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (result.found)
                MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.errorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (result.found) Icons.Default.CheckCircle else Icons.Default.Info,
                    contentDescription = null,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (result.found) stringResource(R.string.found) else stringResource(R.string.not_found),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (result.found) {
                // 核心结果：返回带红框的定位图，点击可全屏放大查看
                result.annotatedBitmap?.let { bmp ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { zoomBitmap = bmp },
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "框出包裹位置的结果图，点击放大",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Surface(
                            color = Color.Black.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    Icons.Default.ZoomIn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "点击放大",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                }
                Text(
                    "包裹在图片中的位置：${result.positionText.ifEmpty { "未确定" }}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "取件码位置：${result.location}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "识别文本：${result.matchedText}   置信度：${(result.confidence * 100).toInt()}%   耗时：${result.elapsedMs}ms",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Text(result.message, style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (result.allTexts.isEmpty()) {
                        "识别到的文本：（无）"
                    } else {
                        "识别到的文本：${result.allTexts.joinToString("、")}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            FilledTonalButton(onClick = onRetake, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.retake))
            }
        }
    }

    zoomBitmap?.let { bmp ->
        ZoomedImageDialog(bitmap = bmp, onDismiss = { zoomBitmap = null })
    }
}

/** 全屏查看标注图：双指缩放 / 拖动 / 双击放大复位，系统返回手势或关闭按钮退出。 */
@Composable
private fun ZoomedImageDialog(bitmap: Bitmap, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        val transformState = rememberTransformableState { zoomChange, panChange, _ ->
            val newScale = (scale * zoomChange).coerceIn(1f, 6f)
            scale = newScale
            offset = if (newScale > 1f) offset + panChange else Offset.Zero
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .transformable(transformState)
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        if (scale > 1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    })
                },
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "放大查看框出的包裹位置",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
            ) {
                Icon(Icons.Default.Close, contentDescription = "关闭", tint = Color.White)
            }
            Text(
                "双指缩放 · 双击放大 · 系统返回手势关闭",
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(24.dp),
            )
        }
    }
}

@Composable
private fun ErrorCard(message: String) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            message,
            modifier = Modifier.padding(20.dp),
            color = MaterialTheme.colorScheme.onErrorContainer,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

// ---- 拍照辅助 ----
private fun createPhotoUri(context: Context): Uri {
    val file = java.io.File(context.cacheDir, "images")
    if (!file.exists()) file.mkdirs()
    val photoFile = java.io.File(file, "capture_${System.currentTimeMillis()}.jpg")
    return androidx.core.content.FileProvider.getUriForFile(
        context, "${context.packageName}.fileprovider", photoFile,
    )
}

/** 取件码完整格式：2 位货架 - 1 位层 - 4 位序号（如 01-2-5726）。 */
private val PickupCodeRegex = Regex("^\\d{2}-\\d-\\d{4}$")

/**
 * 构造"光标固定在末尾"的输入值。
 *
 * 注意：TextFieldValue(text) 的默认 selection 是 TextRange.Zero（光标在开头），
 * 每次输入后重建状态时光标会跳回最前，导致后续数字插到前面、退格删不干净。
 * 程序化重建（补 0、补横杠、截断）时必须用本函数，保证光标在末尾。
 */
private fun codeFieldValue(text: String): TextFieldValue =
    TextFieldValue(text = text, selection = TextRange(text.length))

private fun uriToBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, _, _ -> decoder.isMutableRequired = true }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    } catch (e: Exception) {
        null
    }
}

// ---- 关于页面 ----

/** 关于页：头像、开发者、签名、致谢与开源许可。系统返回手势或底部按钮关闭。 */
@Composable
private fun AboutPage(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.avatar),
                    contentDescription = "开发者头像",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(112.dp)
                        .clip(CircleShape),
                )
                Text(
                    "Val.",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "苦命高三牲",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Text(
                        "由 WorkBuddy 辅助完成",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider()

                AboutInfoRow("应用", stringResource(R.string.app_name))
                AboutInfoRow("版本", BuildConfig.VERSION_NAME)
                AboutInfoRow("端侧识别", "ML Kit Text Recognition v2（离线）")
                AboutInfoRow("可选引擎", "PaddleOCR · RapidOCR 云端兜底")
                AboutInfoRow("开源许可", "MIT License")

                Spacer(Modifier.height(8.dp))
                HorizontalDivider()

                Text(
                    "取件码自动补零、拍照/上传自动识别、画框定位与位置描述，均围绕「最快 + 最准找件」而做。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )

                Spacer(Modifier.height(20.dp))
                FilledTonalButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("关闭")
                }
            }
        }
    }
}

@Composable
private fun AboutInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}
