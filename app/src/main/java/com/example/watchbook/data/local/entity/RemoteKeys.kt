package com.example.watchbook.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "remote_keys",
    primaryKeys = ["movieId", "category"]
)
data class RemoteKeys(
    val movieId: Int,                     // ← no @PrimaryKey annotation
    val category: String,
    val prevKey: Int?,
    val nextKey: Int?
)
