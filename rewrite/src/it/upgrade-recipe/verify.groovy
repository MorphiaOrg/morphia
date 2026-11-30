// The plugin only logs recipes it can't load ("Execution will continue regardless"), so check the log too.
def log = new File(basedir, 'build.log').text
assert !log.contains('Recipe validation error') : 'some UpgradeToMorphia30 recipes failed to load; see build.log'

def demo = new File(basedir, 'src/main/java/demo/Demo.java').text
// a declarative rename
assert demo.contains('Limit.limit(10)') : demo
// a Java recipe that builds its replacement from a template (DatastoreFindCollection)
assert demo.contains('ds.find(Object.class, new FindOptions().collection("other"))') : demo

def pom = new File(basedir, 'pom.xml').text
assert !pom.contains('<version>2.5.3</version>') : 'morphia-core was not upgraded'
return true
