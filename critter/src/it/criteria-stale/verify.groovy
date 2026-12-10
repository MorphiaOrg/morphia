// A use of a property the entity doesn't have must fail the build.

String log = new File(basedir, "build.log").text
assert log.contains("cannot find symbol")
assert log.contains("customer()")

return true
