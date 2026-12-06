package dev.morphia.test.mapping.lazy;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Property;
import dev.morphia.annotations.Reference;
import dev.morphia.query.Query;
import dev.morphia.test.TestBase;
import dev.morphia.test.models.TestEntity;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static dev.morphia.query.filters.Filters.eq;
import static java.util.Arrays.asList;

@Tag("references")
public class LazyInEmbeddedTest extends TestBase {
    @Test
    public void testLoadingOfRefInField() {
        checkForProxyTypes();

        getMapper().map(ContainerWithRefInField.class);
        getMapper().map(OtherEntity.class);

        OtherEntity otherEntity = new OtherEntity();
        ContainerWithRefInField containerWithRefInField = new ContainerWithRefInField();

        getDs().save(asList(otherEntity, containerWithRefInField));

        otherEntity = getDs().find(OtherEntity.class)
                .filter(eq("_id", otherEntity.getId()))
                .find().first();
        containerWithRefInField = getDs().find(ContainerWithRefInField.class)
                .filter(eq("_id", containerWithRefInField.getId()))
                .find().first();
        Assertions.assertNotNull(otherEntity);
        Assertions.assertNotNull(containerWithRefInField);

        final EmbedWithRef embedWithRef = new EmbedWithRef();
        embedWithRef.otherEntity = otherEntity;
        containerWithRefInField.embedWithRef = embedWithRef;

        getDs().save(containerWithRefInField);

        Assertions.assertNotNull(getDs().find(ContainerWithRefInField.class)
                .filter(eq("_id", containerWithRefInField.getId()))
                .find().first());

    }

    @Test
    public void testLoadingOfRefInList() {
        checkForProxyTypes();

        getMapper().map(ContainerWithRefList.class);
        getMapper().map(OtherEntity.class);

        OtherEntity otherEntity = new OtherEntity();
        ContainerWithRefList containerWithRefInList = new ContainerWithRefList();

        getDs().save(asList(otherEntity, containerWithRefInList));

        otherEntity = getDs().find(OtherEntity.class)
                .filter(eq("_id", otherEntity.getId()))
                .find().first();
        containerWithRefInList = getDs().find(ContainerWithRefList.class)
                .filter(eq("_id", containerWithRefInList.getId()))
                .find().first();
        Assertions.assertNotNull(otherEntity);
        Assertions.assertNotNull(containerWithRefInList);

        final EmbedWithRef embedWithRef = new EmbedWithRef();
        embedWithRef.otherEntity = otherEntity;
        containerWithRefInList.embedWithRef.add(embedWithRef);

        getDs().save(asList(otherEntity, containerWithRefInList));

        containerWithRefInList = getDs().find(ContainerWithRefList.class)
                .filter(eq("_id", containerWithRefInList.getId()))
                .find().first();
        Assertions.assertNotNull(containerWithRefInList);

        final Query<ContainerWithRefList> createQuery = getDs().find(ContainerWithRefList.class);
        containerWithRefInList = createQuery.find().iterator().tryNext();
        Assertions.assertNotNull(containerWithRefInList);

    }

    @Test
    public void testLoadingOfRefThroughInheritanceInField() {
        checkForProxyTypes();

        getMapper().map(ContainerWithRefInField.class);
        getMapper().map(OtherEntityChild.class);

        OtherEntityChild otherEntity = new OtherEntityChild();
        ContainerWithRefInField containerWithRefInField = new ContainerWithRefInField();

        getDs().save(asList(otherEntity, containerWithRefInField));

        otherEntity = getDs().find(OtherEntityChild.class)
                .filter(eq("_id", otherEntity.getId()))
                .find().first();
        ContainerWithRefInField reload = getDs().find(ContainerWithRefInField.class)
                .filter(eq("_id", containerWithRefInField.getId()))
                .find().first();
        Assertions.assertNotNull(otherEntity);
        Assertions.assertNotNull(reload);

        final EmbedWithRef embedWithRef = new EmbedWithRef();
        embedWithRef.otherEntity = otherEntity;
        reload.embedWithRef = embedWithRef;

        getDs().save(reload);
        getDs().find(ContainerWithRefInField.class)
                .filter(eq("_id", reload.getId()))
                .find().first();
        containerWithRefInField = getDs().find(ContainerWithRefInField.class)
                .filter(eq("_id", containerWithRefInField.getId()))
                .find().first();
        Assertions.assertNotNull(containerWithRefInField);

    }

    @Test
    public void testLoadingOfRefThroughInheritanceInList() {
        checkForProxyTypes();

        getMapper().map(ContainerWithRefList.class);
        getMapper().map(OtherEntityChild.class);

        OtherEntityChild otherEntity = new OtherEntityChild();
        ContainerWithRefList containerWithRefInList = new ContainerWithRefList();

        getDs().save(asList(otherEntity, containerWithRefInList));

        otherEntity = getDs().find(OtherEntityChild.class)
                .filter(eq("_id", otherEntity.getId()))
                .find().first();
        final ContainerWithRefList reload = getDs().find(ContainerWithRefList.class)
                .filter(eq("_id", containerWithRefInList.getId()))
                .find().first();
        Assertions.assertNotNull(otherEntity);
        Assertions.assertNotNull(reload);

        final EmbedWithRef embedWithRef = new EmbedWithRef();
        embedWithRef.otherEntity = otherEntity;
        reload.embedWithRef.add(embedWithRef);

        getDs().save(asList(otherEntity, reload));

        containerWithRefInList = getDs().find(ContainerWithRefList.class)
                .filter(eq("_id", reload.getId()))
                .find().first();
        Assertions.assertNotNull(containerWithRefInList);
        final Query<ContainerWithRefList> createQuery = getDs().find(ContainerWithRefList.class);
        containerWithRefInList = createQuery.find().iterator().tryNext();
        Assertions.assertNotNull(containerWithRefInList);

    }

    public enum SomeEnum {
        B,
        A
    }

    @Entity
    public static class ContainerWithRefInField extends TestEntity {
        private EmbedWithRef embedWithRef;
    }

    @Entity
    public static class ContainerWithRefList extends TestEntity {
        private List<EmbedWithRef> embedWithRef = new ArrayList<>();
    }

    @Entity("other")
    public static class OtherEntity extends TestEntity {
        @Property(value = "some")
        private SomeEnum someEnum;

        protected OtherEntity() {
        }

        public OtherEntity(SomeEnum someEnum) {
            this.someEnum = someEnum;

        }
    }

    public static class OtherEntityChild extends OtherEntity {
        @Property
        private String name;

        public OtherEntityChild() {
            super(SomeEnum.A);
        }
    }

    @Entity
    public static class EmbedWithRef implements Serializable {

        @Reference(lazy = true)
        private OtherEntity otherEntity;
    }
}
