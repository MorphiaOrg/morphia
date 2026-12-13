package dev.morphia.test

import dev.morphia.query.filters.Filters.eq
import dev.morphia.test.models.DelegatedNull
import dev.morphia.test.models.MyClass
import dev.morphia.test.models.PlayerInfo
import dev.morphia.test.models.VersionedDataClass
import java.util.UUID
import org.bson.types.ObjectId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

open class TestKotlinMapping : TestBase() {
    @Test
    open fun dataClasses() {
        val list = ds.mapper.map(MyClass::class.java, PlayerInfo::class.java)
        assertFalse(list.isEmpty())
        val myClass = ds.save(MyClass(ObjectId(), 42))
        assertEquals(myClass, ds.find(MyClass::class.java).first())

        val uuid = UUID.randomUUID()
        val playerInfo = ds.save(PlayerInfo(uuid))
        assertEquals(playerInfo, ds.find(PlayerInfo::class.java).filter(eq("uuid", uuid)).first())
    }

    @Test
    fun versioning() {
        ds.mapper.map(VersionedDataClass::class.java)
        val versioned = VersionedDataClass(null, "temp")
        ds.save(versioned)
        val loaded = ds.find(VersionedDataClass::class.java).first()

        assertEquals(versioned, loaded)
        assertEquals(1L, loaded?.version)
    }

    @Test
    fun delegated() {
        ds.mapper.map(DelegatedNull::class.java)
        val delegated = DelegatedNull()
        delegated.status = "I'm all set"
        ds.save(delegated)
        val first = ds.find(DelegatedNull::class.java).first()

        assertNotNull(first)
        assertEquals(delegated.status, first?.status)
    }
}
