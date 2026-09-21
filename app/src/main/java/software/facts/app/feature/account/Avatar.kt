package software.facts.app.feature.account

import androidx.compose.ui.res.stringResource
import software.facts.app.R
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import software.facts.app.core.ApiException
import software.facts.app.session.SessionViewModel
import software.facts.app.ui.LocalContainer
import software.facts.app.ui.MessageDialog
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val MAX_SIDE = 1024

/**
 * Tap the picture to choose a new one. The system Photo Picker runs out of process and hands back
 * only the chosen image, so no storage or media permission is needed.
 */
@Composable
fun AvatarPicker(url: String?, session: SessionViewModel) {
    val api = LocalContainer.current.api
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uploading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val photo by produceState<Bitmap?>(null, url) {
        value = url?.let { api.image(it) }?.let { bytes -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
    }

    val unreadable = stringResource(R.string.that_photo_could_not_be_read)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uploading = true
        scope.launch {
            try {
                val jpeg = withContext(Dispatchers.IO) { runCatching { prepareAvatar(context, uri) }.getOrNull() }
                    ?: throw ApiException(0, unreadable)
                session.uploadAvatar(jpeg)
            } catch (e: ApiException) {
                error = e.message
            }
            uploading = false
        }
    }

    Box(
        Modifier.size(60.dp).clickable(
            enabled = !uploading,
            onClickLabel = stringResource(R.string.change_profile_photo),
            role = Role.Button,
        ) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
    ) {
        val bitmap = photo
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), contentDescription = stringResource(R.string.profile_photo), Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Default.AccountCircle, contentDescription = stringResource(R.string.profile_photo), Modifier.fillMaxSize(), tint = MaterialTheme.colorScheme.outlineVariant)
        }
        if (uploading) CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), strokeWidth = 3.dp)
        Icon(
            Icons.Default.PhotoCamera,
            contentDescription = null,
            Modifier.align(Alignment.BottomEnd).size(22.dp).background(MaterialTheme.colorScheme.primary, CircleShape).padding(4.dp),
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }

    MessageDialog(stringResource(R.string.couldnt_update_your_photo), error) { error = null }
}

/** Shrinks the picked image to at most 1024 px on its longer side and encodes it as JPEG, like the iOS app. */
private fun prepareAvatar(context: Context, uri: Uri): ByteArray {
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
        // ImageDecoder applies the EXIF orientation, so portrait photos stay upright.
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = MAX_SIDE.toFloat() / max(info.size.width, info.size.height)
            if (scale < 1) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
        }
    } else {
        val full = context.contentResolver.openInputStream(uri).use(BitmapFactory::decodeStream) ?: error("unreadable")
        val scale = MAX_SIDE.toFloat() / max(full.width, full.height)
        if (scale < 1) Bitmap.createScaledBitmap(full, (full.width * scale).toInt(), (full.height * scale).toInt(), true) else full
    }
    return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
}
