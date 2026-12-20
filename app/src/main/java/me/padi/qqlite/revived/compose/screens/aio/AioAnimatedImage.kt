package me.padi.qqlite.revived.compose.screens.aio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.Animatable
import android.os.Build
import android.view.View
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.dispose
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import coil3.load
import coil3.request.lifecycle
import java.io.File

@Composable
internal fun AioAnimatedImage(
    source: String,
    modifier: Modifier,
    onImageSize: (Int, Int) -> Unit,
    onError: () -> Unit
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reportImageSize by rememberUpdatedState(onImageSize)
    val reportError by rememberUpdatedState(onError)
    key(source, lifecycle) {
        AndroidView(
            factory = { context ->
                AioAnimatedImageView(context, lifecycle).apply {
                    contentDescription = "图片"
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    load(if (source.startsWith("/")) File(source) else source) {
                        lifecycle(lifecycle)
                        decoderFactory(
                            if (Build.VERSION.SDK_INT >= 28) {
                                AnimatedImageDecoder.Factory()
                            } else {
                                GifDecoder.Factory()
                            }
                        )
                        listener(
                            onError = { _, _ -> reportError() },
                            onSuccess = { _, result ->
                                reportImageSize(result.image.width, result.image.height)
                                updatePlayback()
                            }
                        )
                    }
                }
            },
            modifier = modifier,
            onRelease = { view ->
                view.dispose()
                (view.drawable as? Animatable)?.stop()
                view.setImageDrawable(null)
            },
            update = {}
        )
    }
}

// 宿主注入使用平台 ImageView，不依赖宿主的 AppCompat 主题。
@SuppressLint("AppCompatCustomView")
private class AioAnimatedImageView(context: Context, private val lifecycle: Lifecycle) :
    ImageView(context) {

    private val playbackObserver = LifecycleEventObserver { _, _ -> updatePlayback() }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        lifecycle.addObserver(playbackObserver)
    }

    override fun onDetachedFromWindow() {
        lifecycle.removeObserver(playbackObserver)
        updatePlayback(visible = false)
        super.onDetachedFromWindow()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        updatePlayback(isVisible)
    }

    fun updatePlayback(
        visible: Boolean = isAttachedToWindow && isShown && windowVisibility == View.VISIBLE
    ) {
        val animation = drawable as? Animatable ?: return
        if (visible && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            animation.start()
        } else {
            animation.stop()
        }
    }
}
