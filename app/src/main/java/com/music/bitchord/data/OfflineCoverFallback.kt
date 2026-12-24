package com.music.bitchord.data

import coil3.intercept.Interceptor
import coil3.network.HttpException
import coil3.request.CachePolicy
import coil3.request.ErrorResult
import coil3.request.ImageResult
import com.music.bitchord.data.model.artworkSizeVariants

/**
 * Offline, shows a cover from the copy that was saved at another size.
 *
 * Each surface asks for the size it draws, and each size is its own file in
 * the image cache: a downloaded song seen only in a list had no cover in the
 * player once the network was gone. Only a request that never reached a server
 * comes here, and it only ever reads what is already on disk.
 */
class OfflineCoverFallback : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val result = chain.proceed()
        if (result !is ErrorResult || result.throwable is HttpException) return result
        val request = chain.request
        val url = request.data as? String ?: return result
        if (!request.networkCachePolicy.readEnabled || !request.diskCachePolicy.readEnabled) return result
        for (variant in artworkSizeVariants(url)) {
            val saved = chain.withRequest(
                request.newBuilder().data(variant).networkCachePolicy(CachePolicy.DISABLED).build(),
            ).proceed()
            if (saved !is ErrorResult) return saved
        }
        return result
    }
}
