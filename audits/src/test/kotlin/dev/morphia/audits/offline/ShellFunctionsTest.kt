package dev.morphia.audits.offline

import dev.morphia.audits.shell.*
import org.bson.BsonString
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class ShellFunctionsTest {
    @Test
    fun aFunctionIsSentAsItsSourceText() {
        val init = "function() {                 // the initial state\n    return { count: 0 }\n  }"
        // Built by concatenation: trimming a raw string's indent would also change the function's.
        val action =
            "db.sales.aggregate([ { \$group: { _id: null, v: { \$accumulator: {\n" +
                "  init: $init,\n" +
                "  lang: \"js\"\n" +
                "} } } } ])"
        val result =
            ShellPrograms.normalize(
                ShellProgramRequest(
                    dialect = ShellDialect.MONGOSH,
                    blocks = listOf(ProgramBlock("action", action, ProgramRole.ACTION)),
                )
            )
        assertEquals(ShellLiteralState.NORMALIZED, result.state, "${result.problems}")
        val operation = result.commands.single().operation as AggregateOperation
        assertEquals(
            BsonString(init),
            operation.pipeline
                .value()
                .asArray()[0]
                .asDocument()
                .getDocument("\$group")
                .getDocument("v")
                .getDocument("\$accumulator")["init"],
        )
    }
}
