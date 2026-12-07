package com.example

// under method discovery a property named with a Java keyword is seen, and its accessor is escaped
val fallback: String = InvoiceCriteria.default_().path()
val id: String = InvoiceCriteria.id().path()
