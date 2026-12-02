package dev.morphia.test.kotlin.models

import dev.morphia.annotations.Entity
import dev.morphia.annotations.Id
import dev.morphia.annotations.Version
import org.bson.types.ObjectId

@Entity
data class VersionedDataClass(
    @Id var id: ObjectId?,
    val name: String,
    @Version var version: Long = 0,
)
