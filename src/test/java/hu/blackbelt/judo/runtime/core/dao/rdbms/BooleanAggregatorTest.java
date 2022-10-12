package hu.blackbelt.judo.runtime.core.dao.rdbms;

import hu.blackbelt.judo.dao.api.DAO;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.*;
import hu.blackbelt.judo.meta.esm.type.BooleanType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newBooleanTypeBuilder;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class BooleanAggregatorTest {

    private EClass boolerEClass;
    private EClass testerEClass;
    private JudoRuntimeFixture fixture;

    @AfterEach
    void purgeDatabase(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    void testBooleanAggregators(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        /*

        |--------------------------------------------|
        | T || 3 | 2 | 2 | 1 | 1 | 1 | 0 | 0 | 0 | 0 |
        | F || 0 | 1 | 0 | 2 | 1 | 0 | 3 | 2 | 1 | 0 |
        | U || 0 | 0 | 1 | 0 | 1 | 2 | 0 | 1 | 2 | 3 |
        |--------------------------------------------|

        |------------------------------------------------------|
        | A | B | C || anyTrue | allTrue | anyFalse | allFalse |
        | - | - | - ||    F    |    F    |    F     |    F     | *actually: F T F T
        | U | - | - ||    F    |    F    |    F     |    F     |
        | T | - | - ||    T    |    T    |    F     |    F     |
        | F | - | - ||    F    |    F    |    T     |    T     |
        | T | T | T ||    T    |    T    |    F     |    F     |
        | T | T | F ||    T    |    F    |    T     |    F     |
        | T | T | U ||    T    |    F    |    F     |    F     |
        | T | F | F ||    T    |    F    |    T     |    F     |
        | T | F | U ||    T    |    F    |    T     |    F     |
        | T | U | U ||    T    |    F    |    F     |    F     |
        | F | F | F ||    F    |    F    |    T     |    T     |
        | F | F | U ||    F    |    F    |    T     |    F     |
        | F | U | U ||    F    |    F    |    T     |    F     |
        | U | U | U ||    F    |    F    |    F     |    F     |
        |------------------------------------------------------|

        */

        BooleanType booleanType = newBooleanTypeBuilder().withName("Boolean").build();

        EntityType booler = newEntityTypeBuilder()
                .withName("Booler")
                .withAttributes(newDataMemberBuilder()
                                        .withName("b")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.STORED)
                                        .build())
                .build();
        booler.setMappedEntity(booler);

        TransferObjectType tester = newTransferObjectTypeBuilder()
                .withName("Tester")
                .withAttributes(newDataMemberBuilder()
                                        .withName("anyTrue")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("M::Booler!anyTrue(b | b.b)")
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("allTrue")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("M::Booler!allTrue(b | b.b)")
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("anyFalse")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("M::Booler!anyFalse(b | b.b)")
                                        .build(),
                                newDataMemberBuilder()
                                        .withName("allFalse")
                                        .withDataType(booleanType)
                                        .withMemberType(MemberType.DERIVED)
                                        .withGetterExpression("M::Booler!allFalse(b | b.b)")
                                        .build())
                .build();

        Model model = newModelBuilder()
                .withName("M")
                .withElements(booleanType, booler, tester)
                .build();

        fixture = runtimeFixture;
        fixture.setValidateModels(true);
        fixture.init(model, datasourceFixture);
        assertTrue(fixture.isInitialized());

        boolerEClass = fixture.getAsmUtils().getClassByFQName("M._default_transferobjecttypes.Booler").orElseThrow();
        testerEClass = fixture.getAsmUtils().getClassByFQName("M.Tester").orElseThrow();

        // | - | - | - ||    F    |    F    |    F     |    F     | *actually: F T F T
        assertBoolers(false, true, false, true); // TODO: this is questionable

        // | U | - | - ||    F    |    F    |    F     |    F     |
        UUID A = createBooler(null);
        assertBoolers(false, false, false, false);

        // | T | - | - ||    T    |    T    |    F     |    F     |
        A = updateBooler(A, true);
        assertBoolers(true, true, false, false);

        // | F | - | - ||    F    |    F    |    T     |    T     |
        A = updateBooler(A, false);
        assertBoolers(false, false, true, true);

        // | T | T | T ||    T    |    T    |    F     |    F     |
        A = updateBooler(A, true);
        UUID B = createBooler(true);
        UUID C = createBooler(true);
        assertBoolers(true, true, false, false);

        // | T | T | F ||    T    |    F    |    T     |    F     |
        C = updateBooler(C, false);
        assertBoolers(true, false, true, false);

        // | T | T | U ||    T    |    F    |    F     |    F     |
        C = updateBooler(C, null);
        assertBoolers(true, false, false, false);

        // | T | F | F ||    T    |    F    |    T     |    F     |
        B = updateBooler(B, false);
        C = updateBooler(C, false);
        assertBoolers(true, false, true, false);

        // | T | F | U ||    T    |    F    |    T     |    F     |
        C = updateBooler(C, null);
        assertBoolers(true, false, true, false);

        // | T | U | U ||    T    |    F    |    F     |    F     |
        B = updateBooler(B, null);
        assertBoolers(true, false, false, false);

        // | F | F | F ||    F    |    F    |    T     |    T     |
        A = updateBooler(A, false);
        B = updateBooler(B, false);
        C = updateBooler(C, false);
        assertBoolers(false, false, true, true);

        // | F | F | U ||    F    |    F    |    T     |    F     |
        C = updateBooler(C, null);
        assertBoolers(false, false, true, false);

        // | F | U | U ||    F    |    F    |    T     |    F     |
        B = updateBooler(B, null);
        assertBoolers(false, false, true, false);

        // | U | U | U ||    F    |    F    |    F     |    F     |
        A = updateBooler(A, null);
        assertBoolers(false, false, false, false);
    }

    private void assertBoolers(Boolean anyTrue, Boolean allTrue, Boolean anyFalse, Boolean allFalse) {
        Payload result = fixture.getDao().getStaticFeatures(testerEClass);
        assertNotNull(result);
        Boolean anyTrueGot = result.getAs(Boolean.class, "anyTrue");
        assertEquals(anyTrue, anyTrueGot, String.format("anyTrue should be %s, but is %s", anyTrue, anyTrueGot));
        Boolean allTrueGot = result.getAs(Boolean.class, "allTrue");
        assertEquals(allTrue, allTrueGot, String.format("allTrue should be %s, but is %s", allTrue, allTrueGot));
        Boolean anyFalseGot = result.getAs(Boolean.class, "anyFalse");
        assertEquals(anyFalse, anyFalseGot, String.format("anyFalse should be %s, but is %s", anyFalse, anyFalseGot));
        Boolean allFalseGot = result.getAs(Boolean.class, "allFalse");
        assertEquals(allFalse, allFalseGot, String.format("allFalse should be %s, but is %s", allFalse, allFalseGot));
    }

    private UUID createBooler(Boolean b) {
        return fixture.getDao().create(boolerEClass, Payload.map("b", b), DAO.QueryCustomizer.<UUID>builder().build())
                      .getAs(fixture.getIdProvider().getType(), fixture.getIdProvider().getName());
    }

    private UUID updateBooler(UUID boolerId, Boolean b) {
        return fixture.getDao().update(boolerEClass, Payload.map(
                              fixture.getIdProvider().getName(), boolerId,
                              "b", b
                      ), DAO.QueryCustomizer.<UUID>builder().build())
                      .getAs(fixture.getIdProvider().getType(), fixture.getIdProvider().getName());
    }

}
