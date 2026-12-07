// The criteria classes are written while the entities compile, with the stored names worked out at build time.

File generated = new File(basedir, "target/generated-sources/annotations/com/example")

File invoice = new File(generated, "InvoiceCriteria.java")
assert invoice.exists() : "InvoiceCriteria.java should be generated at ${invoice.absolutePath}"
// the naming strategy comes from META-INF/morphia-config.properties
assert invoice.text.contains('child("customer_name")')
assert invoice.text.contains('child("_id")')
assert invoice.text.contains('AddressCriteria.ListNode addresses()')
assert invoice.text.contains('AddressCriteria.MapNode sites()')

File address = new File(generated, "AddressCriteria.java")
assert address.exists() : "AddressCriteria.java should be generated at ${address.absolutePath}"
assert address.text.contains('child("c")')

assert new File(basedir, "target/classes/com/example/Queries.class").exists() : "code using the criteria should compile"

return true
