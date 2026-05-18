package com.team8.backend.domain.auction.service

import com.team8.backend.domain.auction.dto.ImageFile

interface ImageService {
    fun upload(
        file: ImageFile,
        domain: String,
    ): String

    fun delete(imageUrl: String)
}
