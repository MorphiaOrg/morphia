import java.util.concurrent.TimeUnit

File target = new File(basedir, "target")
File bin = new File(System.getProperty("java.home"), "bin")

def launch = { File work, String name, List command ->
    File log = new File(work, name + ".log")
    def process = new ProcessBuilder(command.collect { it.toString() }).directory(work)
            .redirectErrorStream(true).redirectOutput(log).start()
    if (!process.waitFor(2, TimeUnit.MINUTES)) {
        process.descendants().forEach { it.destroyForcibly() }
        process.destroyForcibly()
        assert false : "Timed out launching ${work.name}/${name}, see ${log}"
    }
    [process.exitValue(), log]
}

for (tier in ["reflection", "runtime", "generated"]) {
    File work = new File(target, tier)
    work.mkdirs()
    def jars = [new File(target, "app.jar")]
    jars.addAll(new File(target, "dependency").listFiles().findAll { it.name.endsWith(".jar") }.sort())
    if (tier == "generated") {
        // Load the woven Book before the original entity.
        jars.add(0, new File(target, "app-models.jar"))
    }
    def java = [new File(bin, "java")]
    def app = ["-cp", jars*.absolutePath.join(File.pathSeparator), "com.example.AotCacheApp", tier]
    def strict = ["-XX:AOTMode=on", "-XX:AOTCache=app.aot"]
    File cache = new File(work, "app.aot")
    if (tier == "reflection") {
        cache.text = "invalid cache"
        def (status, log) = launch(work, "invalid", java + strict + app)
        assert status != 0 : "Strict replay accepted an invalid cache, see ${log}"
        assert log.text.contains("Unable to use AOT cache") : "Missing cache rejection in ${log}"
        assert !log.readLines().contains("app started") : "Application started with invalid cache, see ${log}"
        assert cache.delete()
    }

    def (trained, trainingLog) = launch(work, "train", java + ["-XX:AOTCacheOutput=app.aot"] + app)
    assert trained == 0 : "Training failed, see ${trainingLog}"
    assert cache.length() > 0 : "Training produced no cache, see ${trainingLog}"

    def (replayed, replayLog) = launch(work, "replay", java + strict + ["-Xlog:class+load=info"] + app)
    assert replayed == 0 : "Strict replay failed, see ${replayLog}"
    def lines = replayLog.readLines()
    assert lines.contains("tier=" + tier) : "Unexpected codec tier in ${replayLog}"
    assert lines.contains("codec model matches mapper=true") : "Unexpected codec model in ${replayLog}"
    assert lines.contains("round trip=book-1,Dune,1965") : "Round trip failed, see ${replayLog}"
    def model = tier == "reflection" ? "dev.morphia.mapping.codec.pojo.EntityModel" : "com.example.__morphia.book.BookEntityModel"
    assert lines.contains("codec model=" + model) : "Unexpected codec model class in ${replayLog}"
    if (tier != "reflection") {
        assert lines.any { it.contains(" ${model} source: shared objects file") } :
                "BookEntityModel was not shared, see ${replayLog}"
    }
    println "Verified strict AOT replay for ${tier}"
}
return true
