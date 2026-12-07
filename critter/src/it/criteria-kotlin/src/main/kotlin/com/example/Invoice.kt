package com.example

import dev.morphia.annotations.Entity
import dev.morphia.annotations.Id
import dev.morphia.annotations.Reference
import org.bson.types.ObjectId

@Entity
class Invoice(
    @Id var id: ObjectId? = null,
    var customerName: String = "",
    var addresses: MutableList<Address> = mutableListOf(),
    @Reference var replaces: Legacy? = null,
    // not a legal Java identifier: kapt hides the field from the processor
    var `default`: String = "",
)
