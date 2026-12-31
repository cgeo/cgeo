package cgeo.geocaching.connector.oc;

import cgeo.geocaching.connector.capability.OnlineListResult;
import cgeo.geocaching.models.GCList;
import cgeo.geocaching.utils.JsonUtils;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import org.junit.Test;
import static org.assertj.core.api.Assertions.assertThat;

public class OkapiClientListsTest {

    private static JsonNode json(final String json) throws Exception {
        return JsonUtils.reader.readTree(json);
    }

    @Test
    public void testParseLists() throws Exception {
        final List<GCList> lists = OkapiClient.parseLists("Opencaching.DE", (ArrayNode) json("["
                + "{\"id\":17,\"name\":\"Holiday\",\"status\":\"private\",\"last_modified\":\"2026-12-07T15:19:21+01:00\",\"last_added\":null,\"caches_count\":3},"
                + "{\"id\":18,\"name\":\"Empty\",\"status\":\"something_new\",\"last_modified\":\"2026-12-07T14:19:21+00:00\",\"last_added\":null,\"caches_count\":0}]"));
        assertThat(lists).hasSize(2);
        final GCList list = lists.get(0);
        assertThat(list.getGuid()).isEqualTo("17");
        assertThat(list.getName()).isEqualTo("Holiday");
        assertThat(list.getCaches()).isEqualTo(3);
        assertThat(list.getConnectorName()).isEqualTo("Opencaching.DE");
        assertThat(list.isBookmarkList()).isTrue();
        assertThat(list.isDownloadable()).isTrue();
        assertThat(list.getLastGenerationTime()).isEqualTo(1796653161000L);
        // same moment in another time zone
        assertThat(lists.get(1).getLastGenerationTime()).isEqualTo(list.getLastGenerationTime());
    }

    @Test
    public void testParseNoLists() throws Exception {
        assertThat(OkapiClient.parseLists("Opencaching.DE", (ArrayNode) json("[]"))).isEmpty();
    }

    @Test
    public void testCreatedList() throws Exception {
        final OnlineListResult result = OkapiClient.parseCreatedList(json("{\"success\":true,\"messages\":{},\"list\":{\"id\":42,\"name\":\"New\"}}"));
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.getListId()).isEqualTo("42");
        assertThat(result.hasCounts()).isFalse();
    }

    @Test
    public void testListNotCreated() throws Exception {
        final OnlineListResult result = OkapiClient.parseCreatedList(json("{\"success\":false,\"messages\":{\"name\":\"This name is already taken.\"},\"list\":null}"));
        assertThat(result.isSuccess()).isFalse();
        assertThat(result.getListId()).isNull();
        assertThat(result.getErrorMessage()).isEqualTo("This name is already taken.");
    }

    @Test
    public void testAddedCaches() throws Exception {
        final OnlineListResult result = OkapiClient.parseAddedCaches("42", json("{\"added_count\":2,\"not_added\":["
                + "{\"cache_code\":\"OC1\",\"reason\":\"already_on_list\"},"
                + "{\"cache_code\":\"OC2\",\"reason\":\"not_found\"},"
                + "{\"cache_code\":\"OC3\",\"reason\":\"some_future_reason\"}]}"));
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.hasCounts()).isTrue();
        assertThat(result.getAdded()).isEqualTo(2);
        assertThat(result.getAlreadyOnList()).isEqualTo(1);
        assertThat(result.getRejected()).isEqualTo(2);
    }

    @Test
    public void testAllCachesAdded() throws Exception {
        final OnlineListResult result = OkapiClient.parseAddedCaches("42", json("{\"added_count\":5,\"not_added\":[]}"));
        assertThat(result.getAdded()).isEqualTo(5);
        assertThat(result.getAlreadyOnList()).isZero();
        assertThat(result.getRejected()).isZero();
    }
}
