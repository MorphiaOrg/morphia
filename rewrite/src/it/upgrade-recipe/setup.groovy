// Make this project look like a user's: its own Maven root (.mvn) and its own git repository. Cloned under the
// repo's gitignored target/, the plugin would otherwise skip every source file, and the outer repo's .mvn would
// make Maven treat the morphia checkout as the project root.
new File(basedir, '.mvn').mkdirs()
def git = ['git', 'init', '-q', basedir.absolutePath].execute()
git.waitForProcessOutput(System.out, System.err)
assert git.exitValue() == 0 : 'git init failed'
return true
