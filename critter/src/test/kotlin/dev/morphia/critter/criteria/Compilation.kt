package dev.morphia.critter.criteria

import java.io.File
import java.lang.reflect.Modifier
import java.net.URLClassLoader
import javax.annotation.processing.Processor
import javax.tools.Diagnostic
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.ToolProvider

private class Step(val name: String, val arg: Any)

/** A step in a chain that takes an argument, such as `step("at", 0)`. */
fun step(name: String, arg: Any): Any = Step(name, arg)

/** The outcome of a [compile] or [process] call. */
class Compilation(
    val success: Boolean,
    val diagnostics: List<Diagnostic<out JavaFileObject>>,
    /** Qualified class name to generated source. */
    val generated: Map<String, String>,
    /** The class output directory. */
    val output: File,
    private val classpath: List<File>,
) {
    val errors = messages(diagnostics, Diagnostic.Kind.ERROR)
    val warnings =
        messages(diagnostics, Diagnostic.Kind.WARNING) +
            messages(diagnostics, Diagnostic.Kind.MANDATORY_WARNING)
    val notes = messages(diagnostics, Diagnostic.Kind.NOTE)

    private val loader by lazy {
        URLClassLoader(
            (listOf(output) + classpath).map { it.toURI().toURL() }.toTypedArray(),
            javaClass.classLoader,
        )
    }

    /**
     * Calls a static accessor chain reflectively and returns path(). A step is a name or [step].
     */
    fun path(criteriaClass: String, vararg steps: Any): String {
        var target: Any? = null
        var type: Class<*> = loader.loadClass(criteriaClass)
        for (step in steps) {
            val (name, args) =
                if (step is Step) step.name to arrayOf(step.arg)
                else step.toString() to emptyArray()
            val method = type.methods.single { it.name == name && it.parameterCount == args.size }
            target = method.invoke(target, *args)
            type = target.javaClass
        }
        return type.getMethod("path").invoke(target) as String
    }

    /** The names of a criteria class's static accessors. */
    fun accessors(criteriaClass: String): Set<String> =
        loader
            .loadClass(criteriaClass)
            .declaredMethods
            .filter { Modifier.isStatic(it.modifiers) && Modifier.isPublic(it.modifiers) }
            .map { it.name }
            .toSet()

    /** The qualified return type of a static accessor, with `$` for nesting. */
    fun returnType(criteriaClass: String, accessor: String): String =
        loader
            .loadClass(criteriaClass)
            .methods
            .single { it.name == accessor && it.parameterCount == 0 }
            .returnType
            .name

    private fun messages(diagnostics: List<Diagnostic<out JavaFileObject>>, kind: Diagnostic.Kind) =
        diagnostics.filter { it.kind == kind }.map { it.getMessage(null) }
}

/**
 * Compiles Java sources (file name to text) with [CriteriaProcessor] and any extra [processors].
 */
fun compile(
    sources: Map<String, String>,
    options: List<String> = emptyList(),
    resources: Map<String, String> = emptyMap(),
    processors: List<Processor> = emptyList(),
    classpath: List<File> = emptyList(),
): Compilation {
    val root = kotlin.io.path.createTempDirectory("criteria").toFile()
    val files =
        sources.map { (name, text) ->
            File(root, "src/$name").apply {
                parentFile.mkdirs()
                writeText(text)
            }
        }
    return run(root, options, resources, processors, classpath, files, emptyList())
}

private fun run(
    root: File,
    options: List<String>,
    resources: Map<String, String>,
    processors: List<Processor>,
    classpath: List<File>,
    files: List<File>,
    classNames: List<String>,
): Compilation {
    val output = File(root, "classes").apply { mkdirs() }
    val generatedDir = File(root, "generated").apply { mkdirs() }
    resources.forEach { (path, text) ->
        File(output, path).apply {
            parentFile.mkdirs()
            writeText(text)
        }
    }
    val compiler = ToolProvider.getSystemJavaCompiler()
    val diagnostics = DiagnosticCollector<JavaFileObject>()
    val fileManager = compiler.getStandardFileManager(diagnostics, null, null)
    val fullClasspath = classpath.map { it.path } + System.getProperty("java.class.path")
    val arguments =
        listOf(
            "-d",
            output.path,
            "-s",
            generatedDir.path,
            "-cp",
            fullClasspath.joinToString(File.pathSeparator),
        ) + options
    val task =
        compiler.getTask(
            null,
            fileManager,
            diagnostics,
            arguments,
            classNames.ifEmpty { null },
            fileManager.getJavaFileObjectsFromFiles(files),
        )
    if ("-proc:none" !in options) {
        task.setProcessors(listOf(CriteriaProcessor()) + processors)
    }
    val success = task.call()
    val generated =
        generatedDir
            .walkTopDown()
            .filter { it.extension == "java" }
            .associate {
                it.relativeTo(generatedDir)
                    .path
                    .removeSuffix(".java")
                    .replace(File.separatorChar, '.') to it.readText()
            }
    return Compilation(success, diagnostics.diagnostics, generated, output, classpath)
}

/**
 * Runs [CriteriaProcessor] over classes that are already compiled, then compiles what it generated.
 */
fun process(classNames: List<String>, options: List<String> = emptyList()): Compilation {
    val root = kotlin.io.path.createTempDirectory("criteria").toFile()
    val processed =
        run(
            root,
            options + "-proc:only",
            emptyMap(),
            emptyList(),
            emptyList(),
            emptyList(),
            classNames,
        )
    if (!processed.success) {
        return processed
    }
    val files = File(root, "generated").walkTopDown().filter { it.extension == "java" }.toList()
    val compiled =
        run(root, listOf("-proc:none"), emptyMap(), emptyList(), emptyList(), files, emptyList())
    return Compilation(
        compiled.success,
        processed.diagnostics + compiled.diagnostics,
        processed.generated,
        compiled.output,
        emptyList(),
    )
}
