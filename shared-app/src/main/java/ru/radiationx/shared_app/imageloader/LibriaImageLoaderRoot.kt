package ru.radiationx.shared_app.imageloader

import org.koin.core.context.GlobalContext

internal object LibriaImageLoaderRoot {

    fun getImpl(): LibriaImageLoader {
        return GlobalContext.get().get<LibriaImageLoader>()
    }
}