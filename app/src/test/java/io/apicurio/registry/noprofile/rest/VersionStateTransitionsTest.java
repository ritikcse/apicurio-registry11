package io.apicurio.registry.noprofile.rest;

import io.apicurio.registry.AbstractResourceTestBase;
import io.apicurio.registry.rest.client.models.ProblemDetails;
import io.apicurio.registry.rest.client.models.VersionMetaData;
import io.apicurio.registry.rest.client.models.VersionState;
import io.apicurio.registry.rest.client.models.WrappedVersionState;
import io.apicurio.registry.types.ArtifactType;
import io.apicurio.registry.types.ContentTypes;
import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * State changes must follow the transition table in VersionStateExt (#11360).
 */
@QuarkusTest
public class VersionStateTransitionsTest extends AbstractResourceTestBase {

    @Test
    public void testDisabledToSunsetIsRefused() throws Exception {
        String groupId = "VersionStateTransitionsTest_disabledToSunset";
        String artifactId = generateArtifactId();
        createArtifact(groupId, artifactId, ArtifactType.JSON, "{\"type\": \"string\"}",
                ContentTypes.APPLICATION_JSON);

        setState(groupId, artifactId, "1", VersionState.DISABLED);

        // DISABLED -> SUNSET is not in the table: refused, state unchanged
        var exception = assertThrows(ProblemDetails.class,
                () -> setState(groupId, artifactId, "1", VersionState.SUNSET));
        Assertions.assertEquals(400, exception.getStatus());
        assertState(groupId, artifactId, "1", VersionState.DISABLED);

        // Going through DEPRECATED is allowed
        setState(groupId, artifactId, "1", VersionState.DEPRECATED);
        setState(groupId, artifactId, "1", VersionState.SUNSET);
        assertState(groupId, artifactId, "1", VersionState.SUNSET);
    }

    @Test
    public void testSunsetToDisabledIsRefused() throws Exception {
        String groupId = "VersionStateTransitionsTest_sunsetToDisabled";
        String artifactId = generateArtifactId();
        createArtifact(groupId, artifactId, ArtifactType.JSON, "{\"type\": \"string\"}",
                ContentTypes.APPLICATION_JSON);

        setState(groupId, artifactId, "1", VersionState.SUNSET);

        // SUNSET -> DISABLED is not in the table: refused, state unchanged
        var exception = assertThrows(ProblemDetails.class,
                () -> setState(groupId, artifactId, "1", VersionState.DISABLED));
        Assertions.assertEquals(400, exception.getStatus());
        assertState(groupId, artifactId, "1", VersionState.SUNSET);

        // SUNSET -> DEPRECATED is allowed
        setState(groupId, artifactId, "1", VersionState.DEPRECATED);
        assertState(groupId, artifactId, "1", VersionState.DEPRECATED);
    }

    private void setState(String groupId, String artifactId, String version, VersionState state) {
        WrappedVersionState vs = new WrappedVersionState();
        vs.setState(state);
        clientV3.groups().byGroupId(groupId).artifacts().byArtifactId(artifactId)
                .versions().byVersionExpression(version).state().put(vs);
    }

    private void assertState(String groupId, String artifactId, String version, VersionState expected) {
        VersionMetaData md = clientV3.groups().byGroupId(groupId).artifacts().byArtifactId(artifactId)
                .versions().byVersionExpression(version).get();
        Assertions.assertEquals(expected, md.getState());
    }
}
