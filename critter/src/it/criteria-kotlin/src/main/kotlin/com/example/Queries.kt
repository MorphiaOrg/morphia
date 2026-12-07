package com.example

// Kotlin code calling criteria generated as Java, for a Kotlin entity and for a Java one
val city: String = InvoiceCriteria.addresses().city().path()
val legacy: String = LegacyCriteria.invoices().customerName().path()
