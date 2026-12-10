package com.example

import dev.morphia.annotations.Entity
import dev.morphia.annotations.Id
import org.bson.types.ObjectId

@Entity
class Invoice(
    @get:Id var id: ObjectId? = null,
    var customerName: String = "",
    // kapt hides this field, but not its getter and setter
    var `default`: String = "",
)
