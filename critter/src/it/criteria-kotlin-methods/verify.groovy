// Under method discovery kapt still shows the processor a property whose name is a Java keyword, through its accessors.

File invoice = new File(basedir, "target/generated-sources/kapt/compile/com/example/InvoiceCriteria.java")
assert invoice.exists() : "InvoiceCriteria.java should be generated at ${invoice.absolutePath}"
assert invoice.text.contains('PropertyPath default_()')
assert invoice.text.contains('child("default")')
assert invoice.text.contains('child("_id")')
assert invoice.text.contains('child("customerName")')
assert new File(basedir, "build.log").text.contains("discovery: methods, from processor options")
assert new File(basedir, "target/classes/com/example/QueriesKt.class").exists() : "Kotlin code using default_() should compile"

return true
