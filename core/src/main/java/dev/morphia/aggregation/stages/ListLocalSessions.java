package dev.morphia.aggregation.stages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.morphia.aggregation.AggregationException;
import dev.morphia.annotations.internal.MorphiaInternal;
import dev.morphia.sofia.Sofia;

import org.bson.Document;

/**
 * Lists the sessions cached in memory by the mongod or mongos instance the aggregation runs on. The stage must be the first
 * stage of a database-level aggregation ({@code aggregate: 1}) rather than one run against a collection.
 *
 * @aggregation.stage $listLocalSessions
 * @mongodb.server.release 3.6
 * @since 3.0
 */
public class ListLocalSessions extends Stage {
    private final List<Document> users = new ArrayList<>();
    private boolean allUsers;

    /**
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    protected ListLocalSessions() {
        super("$listLocalSessions");
    }

    /**
     * Creates a new stage. With no other options set, the stage lists the sessions of the current authenticated user, or every
     * session when the server runs without access control.
     *
     * @return the new stage
     * @aggregation.stage $listLocalSessions
     * @mongodb.server.release 3.6
     * @since 3.0
     */
    public static ListLocalSessions listLocalSessions() {
        return new ListLocalSessions();
    }

    /**
     * Lists the sessions of all users. This option can not be combined with {@link #user(String, String)}.
     *
     * @param allUsers true to list the sessions of all users
     * @return this
     * @throws AggregationException if users were already added
     */
    public ListLocalSessions allUsers(boolean allUsers) {
        if (allUsers && !users.isEmpty()) {
            throw new AggregationException(Sofia.conflictingStageOptions(stageName(), "allUsers", "users"));
        }
        this.allUsers = allUsers;
        return this;
    }

    /**
     * Adds a user whose sessions to list. Call it once per user. This option can not be combined with {@link #allUsers(boolean)}.
     *
     * @param user the user name
     * @param db   the database the user is defined in
     * @return this
     * @throws AggregationException if {@code allUsers} is set
     */
    public ListLocalSessions user(String user, String db) {
        if (allUsers) {
            throw new AggregationException(Sofia.conflictingStageOptions(stageName(), "users", "allUsers"));
        }
        users.add(new Document("user", user).append("db", db));
        return this;
    }

    /**
     * @return true if all users' sessions are listed
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public boolean allUsers() {
        return allUsers;
    }

    /**
     * @return the users whose sessions are listed
     * @hidden
     * @morphia.internal
     */
    @MorphiaInternal
    public List<Document> users() {
        return Collections.unmodifiableList(users);
    }
}
