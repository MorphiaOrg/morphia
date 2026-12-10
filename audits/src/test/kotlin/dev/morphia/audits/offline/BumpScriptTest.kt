package dev.morphia.audits.offline

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/**
 * `audits/bin/bump-pr.sh` against a local bare `origin` and a fake `gh`. The fake logs every call,
 * and a `git` shim logs pushes, into one `events.log`, so tests can check what happened in which
 * order. Its answers come from files in `state/`.
 */
class BumpScriptTest {
    @TempDir lateinit var temp: Path

    private val root: Path =
        generateSequence(Path.of("").toAbsolutePath()) { it.parent }
            .first { Files.isDirectory(it.resolve("core/src/test/resources")) }
    private val script = root.resolve("audits/bin/bump-pr.sh")
    private val branch = "audits/docs-bump"
    private val pin = "audits/config/manual-baseline-sources.json"
    private val inventory = "audits/catalog/documented-examples.json"
    private val scenario =
        "core/src/test/resources/dev/morphia/test/aggregation/stages/a/b/scenario.json"
    private val previous = "e".repeat(40)

    private lateinit var origin: Path
    private lateinit var seed: Path
    private lateinit var work: Path
    private lateinit var state: Path
    private lateinit var bin: Path
    private lateinit var events: Path
    private lateinit var base: String

    private data class Run(val exit: Int, val output: String)

    private fun run(dir: Path, vararg command: String, env: Map<String, String> = emptyMap()): Run {
        // Output goes to a file, so the timeout holds even if a child keeps its stdout open.
        val output = Files.createTempFile(temp, "run", ".log")
        val process =
            ProcessBuilder(*command)
                .directory(dir.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile())
                .also { builder ->
                    builder.environment()["GIT_CONFIG_GLOBAL"] = "/dev/null"
                    builder.environment()["GIT_CONFIG_NOSYSTEM"] = "1"
                    builder.environment().putAll(env)
                }
                .start()
        if (!process.waitFor(120, TimeUnit.SECONDS)) {
            process.descendants().forEach { it.destroyForcibly() }
            process.destroyForcibly().waitFor()
            throw AssertionError("timed out: ${command.toList()}\n${Files.readString(output)}")
        }
        return Run(process.exitValue(), Files.readString(output))
    }

    private fun git(dir: Path, vararg args: String): String {
        val result =
            run(
                dir,
                "git",
                "-c",
                "user.name=t",
                "-c",
                "user.email=t@example.com",
                "-c",
                "init.defaultBranch=master",
                *args,
            )
        assertEquals(0, result.exit, "git ${args.toList()}: ${result.output}")
        return result.output.trim()
    }

    private fun write(path: Path, text: String) {
        Files.createDirectories(path.parent)
        Files.writeString(path, text)
    }

    private fun pinFile(revision: String) =
        Files.readString(root.resolve(pin))
            .replace(Regex(""""revision": "[0-9a-f]{40}""""), "\"revision\": \"$revision\"")

    @BeforeEach
    fun setUp() {
        origin = temp.resolve("origin.git")
        git(temp, "init", "-q", "--bare", origin.toString())
        seed = temp.resolve("seed")
        git(temp, "clone", "-q", origin.toString(), seed.toString())
        write(seed.resolve(pin), pinFile(previous))
        write(seed.resolve(inventory), "{ \"commit\" : \"$previous\" }\n")
        write(seed.resolve(scenario), "{ \"v\" : 1 }\n")
        write(seed.resolve("pom.xml"), "<project/>\n")
        git(seed, "add", "-A")
        git(seed, "commit", "-q", "-m", "seed")
        git(seed, "push", "-q", "origin", "HEAD:master")
        base = git(seed, "rev-parse", "HEAD")
        work = temp.resolve("work")
        git(temp, "clone", "-q", origin.toString(), work.toString())
        state = temp.resolve("state")
        Files.createDirectories(state)
        write(state.resolve("prs.json"), "[]")
        write(state.resolve("merged.json"), "[]")
        write(state.resolve("comments.json"), "[]")
        write(state.resolve("milestones.json"), "[]")
        events = temp.resolve("events.log")
        Files.writeString(events, "")
        bin = temp.resolve("bin")
        write(
            bin.resolve("git"),
            """
            #!/usr/bin/env bash
            [ "${'$'}1" = push ] && echo "git push ${'$'}*" >> "$events"
            exec /usr/bin/git "${'$'}@"
            """
                .trimIndent() + "\n",
        )
        write(
            bin.resolve("gh"),
            """
            #!/usr/bin/env bash
            echo "gh ${'$'}*" >> "$events"
            state="$state"
            case "${'$'}1 ${'$'}2" in
              "api user") echo bot ;;
              "pr list")
                case "${'$'}*" in
                  *"--state merged"*) cat "${'$'}state/merged.json" ;;
                  *) cat "${'$'}state/prs.json" ;;
                esac ;;
              "pr create") echo '[{"number":99}]' > "${'$'}state/prs.json"; echo https://example.com/pull/99 ;;
              "pr edit") [ "${'$'}FAKE_GH_FAIL" = pr-edit ] && exit 1; true ;;
              "pr comment") true ;;
              "pr close")
                [ -z "${'$'}(/usr/bin/git ls-remote "$origin" refs/heads/$branch)" ] || { echo "branch still exists" >&2; exit 1; } ;;
              api*)
                case "${'$'}*" in
                  *"-X POST"*milestones*) echo '{"number":7}' ;;
                  *milestones*)
                    if [ "${'$'}FAKE_GH_RACE" = 1 ]; then
                      d=${'$'}(mktemp -d)
                      /usr/bin/git clone -q "$origin" "${'$'}d/c"
                      (cd "${'$'}d/c" && /usr/bin/git -c user.name=h -c user.email=h@example.com commit -q --allow-empty -m human \
                        && /usr/bin/git push -q origin HEAD:refs/heads/$branch) >&2
                    fi
                    cat "${'$'}state/milestones.json" ;;
                  *comments*) cat "${'$'}state/comments.json" ;;
                  *) echo "unexpected gh api ${'$'}*" >&2; exit 1 ;;
                esac ;;
              *) echo "unexpected gh ${'$'}*" >&2; exit 1 ;;
            esac
            """
                .trimIndent() + "\n",
        )
        bin.resolve("git").toFile().setExecutable(true)
        bin.resolve("gh").toFile().setExecutable(true)
    }

    /**
     * A bundle against [base] moving the pin to [docs], built the way discover.sh builds it. [edit]
     * changes the scratch tree before it's staged.
     */
    private fun bundle(
        docs: String,
        name: String = docs.take(4),
        empty: Boolean = false,
        bumpBase: String = base,
        edit: (Path) -> Unit = {
            write(it.resolve(pin), pinFile(docs))
            write(it.resolve(inventory), "{ \"commit\" : \"$docs\" }\n")
            write(it.resolve(scenario), "{ \"v\" : \"$docs\" }\n")
        },
    ): Path {
        val dir = temp.resolve("bundle-$name")
        val scratch = temp.resolve("scratch-$name")
        git(temp, "clone", "-q", origin.toString(), scratch.toString())
        git(scratch, "checkout", "-q", bumpBase)
        if (!empty) edit(scratch)
        git(scratch, "add", "-A")
        Files.createDirectories(dir)
        Files.writeString(
            dir.resolve("bump.patch"),
            git(scratch, "diff", "--cached", "--binary", "HEAD").let {
                if (it.isEmpty()) "" else "$it\n"
            },
        )
        write(dir.resolve("bump-body.md"), "body for $docs\n")
        write(
            dir.resolve("bump.json"),
            """{"base":"$bumpBase","docs":"$docs","empty":$empty,"milestone":"3.0.0",""" +
                """"previous":"$previous","schemaVersion":1,"tests":"passed"}""",
        )
        return dir
    }

    private fun bump(
        bundle: Path,
        token: String = "t",
        env: Map<String, String> = emptyMap(),
    ): Run {
        val out = temp.resolve("out-${System.nanoTime()}/published.txt")
        val result =
            run(
                work,
                "bash",
                script.toString(),
                bundle.toString(),
                out.toString(),
                env =
                    mapOf(
                        "PATH" to "$bin:${System.getenv("PATH")}",
                        "GH_TOKEN" to token,
                        "GITHUB_REPOSITORY" to "o/r",
                        "DEFAULT_BRANCH" to "master",
                    ) + env,
            )
        lastPublished = if (Files.exists(out)) Files.readString(out).trim() else "missing"
        return result
    }

    private var lastPublished = ""

    private fun remoteTip(): String? =
        git(temp, "ls-remote", origin.toString(), "refs/heads/$branch")
            .takeIf { it.isNotEmpty() }
            ?.substringBefore('\t')

    private fun trailer(commit: String, key: String): String {
        git(work, "fetch", "-q", "origin", "+refs/heads/$branch:refs/remotes/origin/$branch")
        return git(work, "log", "-1", "--format=%(trailers:key=$key,valueonly)", commit)
    }

    private fun log() = Files.readString(events)

    private val a = "a".repeat(40)
    private val b = "b".repeat(40)

    /** The bot's branch for docs [a], with its PR open as #5. */
    private fun botBranch(): String {
        assertEquals(0, bump(bundle(a)).exit, log())
        write(state.resolve("prs.json"), """[{"number":5}]""")
        Files.writeString(events, "")
        return remoteTip()!!
    }

    /** Pushes a commit by a person on top of [tip], keeping or [amend]ing it. */
    private fun humanPush(tip: String, amend: Boolean = false): String {
        val clone = temp.resolve("human-${System.nanoTime()}")
        git(temp, "clone", "-q", "-b", branch, origin.toString(), clone.toString())
        assertEquals(tip, git(clone, "rev-parse", "HEAD"))
        write(clone.resolve(scenario), "{ \"fixed\" : true }\n")
        git(clone, "add", "-A")
        if (amend) git(clone, "commit", "-q", "--amend", "--no-edit")
        else git(clone, "commit", "-q", "-m", "fix")
        git(clone, "push", "-q", "-f", "origin", "HEAD:refs/heads/$branch")
        return git(clone, "rev-parse", "HEAD")
    }

    @Test
    fun aFirstBumpPushesOneBotCommitAndOpensThePr() {
        val result = bump(bundle(a))
        assertEquals(0, result.exit, result.output)
        val tip = remoteTip()!!
        git(work, "fetch", "-q", "origin")
        assertEquals("1", git(work, "rev-list", "--count", "origin/master..$tip"))
        assertEquals(a, trailer(tip, "Docs-Bump"))
        assertEquals(git(work, "rev-parse", "$tip^{tree}"), trailer(tip, "Docs-Bump-Tree"))
        assertTrue(log().lines().any { "pr create" in it && "--body-file" in it }, log())
        assertTrue(log().contains("-X POST"), "a missing milestone is created: ${log()}")
        assertEquals("published=true", lastPublished)
    }

    @Test
    fun aBotBranchIsRegenerated() {
        val first = botBranch()
        val result = bump(bundle(b))
        assertEquals(0, result.exit, result.output)
        val tip = remoteTip()!!
        assertNotEquals(first, tip)
        assertEquals(b, trailer(tip, "Docs-Bump"))
        assertEquals("1", git(work, "rev-list", "--count", "origin/master..$tip"))
        assertTrue(log().contains("gh pr edit 5"), log())
        assertFalse(log().contains("pr create"), log())
        assertEquals("published=true", lastPublished)
    }

    @Test
    fun aHumanCommitFreezesTheBranch() {
        val mine = humanPush(botBranch())
        val result = bump(bundle(b))
        assertEquals(0, result.exit, result.output)
        assertEquals(mine, remoteTip())
        assertFalse(log().contains("pr edit"), log())
        assertTrue(
            log().lines().any { "pr comment 5" in it && "<!-- docs-bump:$b -->" in it },
            log(),
        )
        assertEquals("published=false", lastPublished)

        // Once commented for this docs head, the bot doesn't repeat itself...
        write(
            state.resolve("comments.json"),
            """[{"user":{"login":"bot"},"body":"x <!-- docs-bump:$b -->"}]""",
        )
        Files.writeString(events, "")
        assertEquals(0, bump(bundle(b, name = "b2")).exit)
        assertFalse(log().contains("pr comment"), log())

        // ...but it only trusts its own comments.
        write(
            state.resolve("comments.json"),
            """[{"user":{"login":"someone"},"body":"x <!-- docs-bump:$b -->"}]""",
        )
        Files.writeString(events, "")
        assertEquals(0, bump(bundle(b, name = "b3")).exit)
        assertTrue(log().contains("pr comment 5"), log())
    }

    @Test
    fun anAmendedBotCommitIsTheHumans() {
        val amended = humanPush(botBranch(), amend = true)
        // The amend kept the bot's message and trailers, but not its tree.
        assertEquals(a, trailer(amended, "Docs-Bump"))
        val result = bump(bundle(b))
        assertEquals(0, result.exit, result.output)
        assertEquals(amended, remoteTip())
        assertTrue(log().contains("pr comment 5"), log())
        assertEquals("published=false", lastPublished)
    }

    @Test
    fun aPushDuringTheRunWins() {
        val result = bump(bundle(a), env = mapOf("FAKE_GH_RACE" to "1"))
        assertNotEquals(0, result.exit, result.output)
        val tip = remoteTip()!!
        git(work, "fetch", "-q", "origin")
        assertEquals("human", git(work, "log", "-1", "--format=%s", tip))
        assertEquals("published=false", lastPublished)
    }

    @Test
    fun aFailedBodyEditIsNotPublished() {
        botBranch()
        val result = bump(bundle(b), env = mapOf("FAKE_GH_FAIL" to "pr-edit"))
        assertNotEquals(0, result.exit, result.output)
        assertEquals("published=false", lastPublished)
        assertEquals(b, trailer(remoteTip()!!, "Docs-Bump"))
        val lines = log().lines()
        val push = lines.indexOfFirst { it.startsWith("git push") }
        val edit = lines.indexOfFirst { "pr edit" in it }
        assertTrue(push in 0 until edit, log())
    }

    @Test
    fun aMovedBaseWaits() {
        val dir = bundle(a)
        write(seed.resolve("other.txt"), "x\n")
        git(seed, "add", "-A")
        git(seed, "commit", "-q", "-m", "moved")
        git(seed, "push", "-q", "origin", "HEAD:master")
        val result = bump(dir)
        assertEquals(0, result.exit, result.output)
        assertEquals(null, remoteTip())
        assertFalse(log().contains("git push"), log())
        assertEquals("published=false", lastPublished)
    }

    @Test
    fun aPatchOutsideTheAllowlistIsRefused() {
        val outside =
            bundle(a, name = "pom") { write(it.resolve("pom.xml"), "<project>x</project>\n") }
        assertNotEquals(0, bump(outside).exit)
        val renamed =
            bundle(a, name = "rename") {
                Files.createDirectories(it.resolve("audits/bin"))
                Files.move(it.resolve(scenario), it.resolve("audits/bin/x"))
            }
        assertTrue(
            Files.readString(renamed.resolve("bump.patch")).contains("rename to audits/bin/x")
        )
        assertNotEquals(0, bump(renamed).exit)
        assertEquals(null, remoteTip())
        assertFalse(log().contains("git push"), log())
    }

    @Test
    fun anEmptyPatchDeletesThenCloses() {
        botBranch()
        val result = bump(bundle(b, empty = true))
        assertEquals(0, result.exit, result.output)
        assertEquals(null, remoteTip())
        // The fake gh fails a close while the branch still exists. GitHub closes a PR whose branch
        // is deleted, so the explanation is a comment of its own, made after the delete.
        val lines = log().lines()
        val delete = lines.indexOfFirst { it.startsWith("git push") }
        val comment = lines.indexOfFirst { "pr comment 5" in it }
        assertTrue(delete in 0 until comment, log())
        assertTrue(log().contains("gh pr close 5"), log())
    }

    @Test
    fun aRenameFromOutsideTheAllowlistIsRefused() {
        val renamed =
            bundle(a, name = "rename-in") {
                Files.move(
                    it.resolve("pom.xml"),
                    it.resolve(scenario.replace("/b/", "/c/")).also { target ->
                        Files.createDirectories(target.parent)
                    },
                )
            }
        assertTrue(Files.readString(renamed.resolve("bump.patch")).contains("rename from pom.xml"))
        assertNotEquals(0, bump(renamed).exit)
        assertEquals(null, remoteTip())
    }

    @Test
    fun anImplicitRenameIsRefused() {
        // A hand-made patch whose old and new paths differ: git apply deletes pom.xml, though
        // neither its numstat nor its summary names it.
        val dir = bundle(a, name = "implicit")
        val target = scenario.replace("/b/", "/fresh/")
        Files.writeString(
            dir.resolve("bump.patch"),
            "diff --git a/pom.xml b/$target\n--- a/pom.xml\n+++ b/$target\n" +
                "@@ -1 +1 @@\n-<project/>\n+{}\n",
        )
        assertNotEquals(0, bump(dir).exit)
        assertEquals(null, remoteTip())
    }

    @Test
    fun aSymlinkIsRefused() {
        val linked =
            bundle(a, name = "link") {
                Files.createSymbolicLink(
                    it.resolve(scenario.replace("/b/", "/l/")).also { link ->
                        Files.createDirectories(link.parent)
                    },
                    Path.of("../../../../../../../../../pom.xml"),
                )
            }
        assertNotEquals(0, bump(linked).exit)
        assertEquals(null, remoteTip())
    }

    @Test
    fun aTabInAPathIsRefused() {
        val tabbed = bundle(a, name = "tab") { write(it.resolve("$scenario\tunexpected"), "{}\n") }
        assertNotEquals(0, bump(tabbed).exit)
        assertEquals(null, remoteTip())
    }

    @Test
    fun aModeChangeInALargePatchIsRefused() {
        // Enough files that the summary outgrows a pipe's buffer.
        (1..1500).forEach { write(seed.resolve(scenario.replace("/b/", "/m$it/")), "{}\n") }
        git(seed, "add", "-A")
        git(seed, "commit", "-q", "-m", "many")
        git(seed, "push", "-q", "origin", "HEAD:master")
        base = git(seed, "rev-parse", "HEAD")
        val modes =
            bundle(a, name = "modes") { tree ->
                (1..1500).forEach {
                    tree.resolve(scenario.replace("/b/", "/m$it/")).toFile().setExecutable(true)
                }
            }
        assertNotEquals(0, bump(modes).exit)
        assertEquals(null, remoteTip())
    }

    @Test
    fun aMissingBundleFails() {
        val dir = bundle(a)
        Files.delete(dir.resolve("bump.json"))
        assertNotEquals(0, bump(dir).exit)
        assertEquals("", log())
    }

    @Test
    fun noTokenIsNotPublished() {
        val result = bump(bundle(a), token = "")
        assertEquals(0, result.exit, result.output)
        assertEquals("published=false", lastPublished)
        assertEquals("", log())
    }

    @Test
    fun anUnmergedHumanBranchWithoutAPrIsLeft() {
        val mine = humanPush(botBranch())
        write(state.resolve("prs.json"), "[]")
        val result = bump(bundle(b))
        assertNotEquals(0, result.exit, result.output)
        assertEquals(mine, remoteTip())
        assertEquals("published=false", lastPublished)
    }

    @Test
    fun aForksPrOnTheSameBranchNameIsIgnored() {
        write(state.resolve("prs.json"), """[{"number":8,"isCrossRepository":true}]""")
        val result = bump(bundle(a))
        assertEquals(0, result.exit, result.output)
        assertTrue(log().contains("pr create"), log())
        assertFalse(log().contains("pr edit 8") || log().contains("pr comment 8"), log())
    }

    @Test
    fun aSquashMergedHumanBranchIsCleanedUp() {
        val mine = humanPush(botBranch())
        // Its PR was squash-merged and the branch kept: the tip isn't in master, but it was merged.
        write(state.resolve("prs.json"), "[]")
        write(
            state.resolve("merged.json"),
            """[{"number":5,"headRefOid":"$mine","isCrossRepository":false}]""",
        )
        val result = bump(bundle(b))
        assertEquals(0, result.exit, result.output)
        assertEquals(b, trailer(remoteTip()!!, "Docs-Bump"))
        assertEquals("published=true", lastPublished)
    }

    @Test
    fun aMergedHumanBranchIsCleanedUp() {
        // A person's branch whose tip is already in master, with no PR open.
        git(seed, "push", "-q", "origin", "HEAD:refs/heads/$branch")
        val result = bump(bundle(a))
        assertEquals(0, result.exit, result.output)
        assertEquals(a, trailer(remoteTip()!!, "Docs-Bump"))
        assertEquals("published=true", lastPublished)
    }
}
