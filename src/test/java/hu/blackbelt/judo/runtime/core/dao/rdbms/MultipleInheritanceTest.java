package hu.blackbelt.judo.runtime.core.dao.rdbms;

import hu.blackbelt.judo.dao.api.*;
import hu.blackbelt.judo.meta.esm.namespace.Model;
import hu.blackbelt.judo.meta.esm.structure.EntityType;
import hu.blackbelt.judo.meta.esm.structure.OneWayRelationMember;
import hu.blackbelt.judo.meta.esm.type.StringType;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.*;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.List;
import java.util.UUID;

import static hu.blackbelt.judo.meta.esm.namespace.util.builder.NamespaceBuilders.newModelBuilder;
import static hu.blackbelt.judo.meta.esm.structure.MemberType.STORED;
import static hu.blackbelt.judo.meta.esm.structure.RelationKind.COMPOSITION;
import static hu.blackbelt.judo.meta.esm.structure.util.builder.StructureBuilders.*;
import static hu.blackbelt.judo.meta.esm.type.util.builder.TypeBuilders.newStringTypeBuilder;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class MultipleInheritanceTest {

    public static final String MODEL_NAME = "M";

    public static final String DTO_PACKAGE = MODEL_NAME + "._default_transferobjecttypes";

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    @Test
    public void testMultipleInheritance(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        StringType stringType = newStringTypeBuilder().withName("String").withMaxLength(255).build();

        EntityType b = newEntityTypeBuilder()
                .withName("B")
                .withAttributes(newDataMemberBuilder()
                                        .withName("nameB")
                                        .withRequired(true)
                                        .withMemberType(STORED)
                                        .withDataType(stringType)
                                        .build())
                .build();
        b.setMappedEntity(b);

        EntityType c = newEntityTypeBuilder()
                .withName("C")
                .withGeneralizations(newGeneralizationBuilder().withTarget(b).build())
                .withAttributes(newDataMemberBuilder()
                                        .withName("nameC")
                                        .withRequired(true)
                                        .withMemberType(STORED)
                                        .withDataType(stringType)
                                        .build())
                .build();
        c.setMappedEntity(c);

        EntityType d = newEntityTypeBuilder()
                .withName("D")
                .withAttributes(newDataMemberBuilder()
                                        .withName("nameD")
                                        .withRequired(true)
                                        .withMemberType(STORED)
                                        .withDataType(stringType)
                                        .build())
                .build();
        d.setMappedEntity(d);

        OneWayRelationMember multipleDonB = newOneWayRelationMemberBuilder()
                .withName("multipleDonB")
                .withTarget(d)
                .withMemberType(STORED)
                .withLower(0).withUpper(-1)
                .withRelationKind(COMPOSITION)
                .build();
        b.getRelations().add(multipleDonB);

        EntityType e = newEntityTypeBuilder()
                .withName("E")
                .withGeneralizations(List.of(newGeneralizationBuilder().withTarget(c).build(),
                                             newGeneralizationBuilder().withTarget(d).build()))
                .withAttributes(newDataMemberBuilder()
                                        .withName("nameE")
                                        .withRequired(true)
                                        .withMemberType(STORED)
                                        .withDataType(stringType)
                                        .build())
                .build();
        e.setMappedEntity(e);

        Model model = newModelBuilder()
                .withName(MODEL_NAME)
                .withElements(stringType, b, c, d, e)
                .build();

        runtimeFixture.setValidateModels(true);
        runtimeFixture.init(model, datasourceFixture);
        assertTrue(runtimeFixture.isInitialized());

        DAO<UUID> dao = runtimeFixture.getDao();
        IdentifierProvider<UUID> idProvider = runtimeFixture.getIdProvider();
        Class<UUID> idType = idProvider.getType();
        String idName = idProvider.getName();

        EClass eEClass = runtimeFixture.getAsmUtils().getClassByFQName(DTO_PACKAGE + ".E").orElseThrow();

        /*
            SELECT t05.TYPE AS t05_TYPE, t05.CREATE_USERNAME AS t05_CREATE_USERNAME, t05.ID AS t05_ID, t05.CREATE_TIMESTAMP AS t05_CREATE_TIMESTAMP,
                   t05.UPDATE_TIMESTAMP AS t05_UPDATE_TIMESTAMP, t05.CREATE_USER_ID AS t05_CREATE_USER_ID, t05.UPDATE_USER_ID AS t05_UPDATE_USER_ID,
                   t05.UPDATE_USERNAME AS t05_UPDATE_USERNAME, CAST(t05.C_NAMED AS VARCHAR(255)) AS nameD_5, t05.VERSION AS t05_VERSION,
                   aggr_ss17.__parent_t08_ID AS __parent_t08_ID
            FROM T_M_D AS t05
                JOIN (SELECT DISTINCT j_ss17t08.ID AS __parent_t08_ID, j_ss17j19.ID AS j19_ID
                    FROM T_M_E AS j_ss17t08
                        LEFT OUTER JOIN T_M_E AS j_ss17j18 ON (j_ss17t08.ID = j_ss17j18.ID)
                        LEFT OUTER JOIN T_M_D AS j_ss17j19 ON (j_ss17j18_a01.ID = j_ss17j19.C_M_B_MULTIPLEDONB_ID)
                    WHERE j_ss17j19.ID IS NOT NULL AND j_ss17t08.ID IN (?)
                ) AS aggr_ss17 ON (t05.ID = aggr_ss17.j19_ID)

            FIXME: JNG-4266 - j_ss17j18_a01 table is missing
        */

        Payload result = dao.create(eEClass, Payload.map(
                "nameB", "BE1",
                "nameC", "CE1",
                "nameD", "DE1",
                "nameE", "EE1"
        ), DAO.QueryCustomizer.<UUID>builder().build());

    }

}
