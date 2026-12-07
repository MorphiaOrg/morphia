// kapt runs the criteria processor over Kotlin and Java entities alike, and Kotlin code compiles against the result.

File generated = new File(basedir, "target/generated-sources/kapt/compile/com/example")

File invoice = new File(generated, "InvoiceCriteria.java")
assert invoice.exists() : "InvoiceCriteria.java should be generated at ${invoice.absolutePath}"
// the naming strategy is a processor option: kapt runs before resources are copied
assert invoice.text.contains('child("customer_name")')
assert invoice.text.contains('child("_id")')
assert invoice.text.contains('AddressCriteria.ListNode addresses()')
// kapt hides a field whose name is not a legal Java identifier, so it gets no accessor
assert !invoice.text.contains('default_()') && !invoice.text.contains('child("default")')
// a reference ends the chain
assert invoice.text.contains('dev.morphia.criteria.PropertyPath replaces()')

assert new File(generated, "AddressCriteria.java").text.contains('child("c")')

// the Java entity's criteria come from kapt alone
def legacy = []
new File(basedir, "target").eachFileRecurse { if (it.name == "LegacyCriteria.java") legacy << it }
assert legacy.size() == 1 : "LegacyCriteria.java should be generated once: ${legacy}"

assert new File(basedir, "build.log").text.contains("Tests run: 2, Failures: 0, Errors: 0, Skipped: 0")

return true
