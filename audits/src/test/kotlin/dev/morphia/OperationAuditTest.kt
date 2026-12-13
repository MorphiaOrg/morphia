package dev.morphia

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class OperationAuditTest {
    @Test
    fun audits() {
        var remaining = 0
        var created = 0

        with(
            OperationAudit.parse(taglet = "@query.filter")
                .audit(
                    "query-filters",
                    "https://docs.mongodb.com/manual/reference/operator/query/",
                    listOf("$", "\$rand"),
                )
        ) {
            remaining += first
            created += second
        }

        with(
            OperationAudit.parse(taglet = "@update.operator")
                .audit(
                    "update-operators",
                    "https://docs.mongodb.com/manual/reference/operator/update/",
                    listOf("$", "$[]", "$[<identifier>]", "\$position", "\$slice", "\$sort"),
                )
        ) {
            remaining += first
            created += second
        }

        with(
            OperationAudit.parse(taglet = "@aggregation.expression")
                .audit(
                    "aggregation-pipeline",
                    "https://docs.mongodb.com/manual/reference/operator/aggregation-pipeline",
                    listOf(
                        "$",
                        "\$listSessions",
                        "\$listLocalSessions",
                        "\$search", /* not terribly well doc'd.  atlas only? */
                        "\$shardedDataDistribution", /* not terribly well doc'd.  atlas only? */
                    ),
                )
        ) {
            remaining += first
            created += second
        }

        with(
            OperationAudit.parse(taglet = "@aggregation.expression")
                .audit(
                    "aggregation-expressions",
                    "https://docs.mongodb.com/manual/reference/operator/aggregation/index.html",
                    listOf("$", "\$addFields", "\$group", "\$project"),
                )
        ) {
            remaining += first
            created += second
        }

        println("$remaining items to handle")
        assertEquals(0, created)
    }
}
