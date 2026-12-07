package com.example

import dev.morphia.annotations.Entity
import dev.morphia.annotations.Property

@Entity class Address(@field:Property("c") var city: String = "")
