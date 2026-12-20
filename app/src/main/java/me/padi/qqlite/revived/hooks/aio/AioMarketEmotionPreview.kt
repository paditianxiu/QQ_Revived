package me.padi.qqlite.revived.hooks.aio

import android.app.Activity
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.annotation.MainThread
import java.lang.reflect.Proxy

internal class AioMarketEmotionPreview(private val hostClassLoader: ClassLoader) {
    private val adapterAccess by lazy {
        runCatching { AdapterAccess(hostClassLoader) }
            .onFailure { Log.w(TAG, "Cannot resolve host favorite sticker adapter", it) }
            .getOrNull()
    }

    @MainThread
    fun createView(activity: Activity, item: Any): View? {
        val access = adapterAccess ?: return null
        return runCatching { access.createImageView(activity, item) }
            .onFailure { Log.w(TAG, "Cannot bind host favorite sticker preview", it) }
            .getOrNull()
    }

    private class AdapterAccess(classLoader: ClassLoader) {
        private val adapterClass = classLoader.loadClass(ADAPTER_CLASS)
        private val callbackClass = classLoader.loadClass("kotlin.jvm.functions.Function1")
        private val constructor = adapterClass.getConstructor(
            Activity::class.java,
            callbackClass,
            callbackClass
        )
        private val createHolder = adapterClass.getMethod(
            "onCreateViewHolder",
            ViewGroup::class.java,
            Int::class.javaPrimitiveType
        )
        private val bindHolder = adapterClass.getMethod(
            "onBindViewHolder",
            createHolder.returnType,
            Int::class.javaPrimitiveType
        )
        private val items = adapterClass.getDeclaredField("c").apply { isAccessible = true }
        private val holderBinding = classLoader.loadClass("$ADAPTER_CLASS\$Holder")
            .getDeclaredField("a").apply { isAccessible = true }
        private val bindingImage = holderBinding.type.getDeclaredField("b").apply {
            isAccessible = true
        }
        private val noOpClick = Proxy.newProxyInstance(
            classLoader, arrayOf(callbackClass)
        ) { _, _, _ -> null }

        fun createImageView(activity: Activity, item: Any): ImageView {
            // 每个预览独立绑定，避免宿主异步回调更新已换绑的表情视图。
            val adapter = constructor.newInstance(activity, noOpClick, noOpClick)
            @Suppress("UNCHECKED_CAST")
            (items.get(adapter) as MutableList<Any>).add(item)

            val holder = createHolder.invoke(adapter, FrameLayout(activity), 0)
            val image = bindingImage.get(holderBinding.get(holder)) as ImageView
            bindHolder.invoke(adapter, holder, 0)

            (image.parent as? ViewGroup)?.removeView(image)
            image.layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            image.scaleType = ImageView.ScaleType.FIT_CENTER
            image.isClickable = false
            image.isLongClickable = false
            image.isFocusable = false
            return image
        }
    }

    private companion object {
        const val TAG = "QQRevived.Aio"
        const val ADAPTER_CLASS = "com.tencent.qqnt.watch.emotion.fav.FavEmotionGridAdapter"
    }
}
