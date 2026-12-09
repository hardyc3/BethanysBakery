package com.bethanysbakery.admin.feature.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.bethanysbakery.admin.core.network.AdminApi;
import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.google.gson.Gson;

import java.util.List;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import okhttp3.Headers;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import okhttp3.MediaType;
import okhttp3.ResponseBody;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import retrofit2.Retrofit;
import retrofit2.Response;
import retrofit2.converter.gson.GsonConverterFactory;

class CatalogRepositoryTest {
    private MockWebServer server;
    private CatalogRepository repository;
    private AdminApi api;

    @BeforeEach
    void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        api = new Retrofit.Builder()
                .baseUrl(server.url("/admin/v1/"))
                .client(new OkHttpClient())
                .addConverterFactory(GsonConverterFactory.create(new Gson()))
                .build()
                .create(AdminApi.class);
        repository = new CatalogRepository(api);
    }

    @AfterEach
    void tearDown() throws Exception {
        server.close();
    }

    @Test
    void listsTemplatesWithActiveFilter() throws Exception {
        server.enqueue(json(200, "[{\"id\":\"t1\",\"name\":\"Cupcake\",\"active\":true,"
                + "\"allergenTags\":[],\"customizationGroups\":[],\"version\":1}]"));

        ApiCallResult<List<ItemTemplate>> result = repository.list(true);

        assertInstanceOf(ApiCallResult.Success.class, result);
        assertEquals("Cupcake", ((ApiCallResult.Success<List<ItemTemplate>>) result)
                .getValue().get(0).name);
        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/admin/v1/item-templates?active=true", request.getTarget());
    }

    @Test
    void createsTemplateWithReplacementBody() throws Exception {
        server.enqueue(json(201, templateJson()));
        ItemTemplateWrite write = new ItemTemplateWrite(
                "Cupcake", null, null, null, List.of("milk"), true, List.of());

        ApiCallResult<ItemTemplate> result = repository.create(write);

        assertInstanceOf(ApiCallResult.Success.class, result);
        RecordedRequest request = server.takeRequest();
        assertEquals("POST", request.getMethod());
        assertEquals("/admin/v1/item-templates", request.getTarget());
        String body = request.getBody().utf8();
        assertTrue(body.contains("\"name\":\"Cupcake\""));
        assertTrue(body.contains("\"allergenTags\":[\"milk\"]"));
    }

    @Test
    void replacesTemplateAndDeactivatesWithDelete() throws Exception {
        server.enqueue(json(200, templateJson()));
        ApiCallResult<ItemTemplate> fetched = repository.get("t1");
        assertInstanceOf(ApiCallResult.Success.class, fetched);
        RecordedRequest getRequest = server.takeRequest();
        assertEquals("GET", getRequest.getMethod());
        assertEquals("/admin/v1/item-templates/t1", getRequest.getTarget());

        server.enqueue(json(200, templateJson()));
        ApiCallResult<ItemTemplate> replaced = repository.replace("t1",
                new ItemTemplateWrite("Cupcake", null, null, null, List.of(), true, List.of()));
        assertInstanceOf(ApiCallResult.Success.class, replaced);
        RecordedRequest replaceRequest = server.takeRequest();
        assertEquals("PUT", replaceRequest.getMethod());
        assertEquals("/admin/v1/item-templates/t1", replaceRequest.getTarget());

        server.enqueue(new MockResponse(204, Headers.of(), ""));
        ApiCallResult<Void> deactivated = repository.deactivate("t1");
        assertInstanceOf(ApiCallResult.Success.class, deactivated);
        RecordedRequest deactivateRequest = server.takeRequest();
        assertEquals("DELETE", deactivateRequest.getMethod());
        assertEquals("/admin/v1/item-templates/t1", deactivateRequest.getTarget());

        server.enqueue(new MockResponse(204, Headers.of(), ""));
        assertInstanceOf(ApiCallResult.Success.class, repository.deleteMedia("media1"));
        RecordedRequest deleteMediaRequest = server.takeRequest();
        assertEquals("DELETE", deleteMediaRequest.getMethod());
        assertEquals("/admin/v1/media/media1", deleteMediaRequest.getTarget());
    }

    @Test
    void uploadsPhotoAsMultipartAndMapsServerValidationErrors() throws Exception {
        server.enqueue(json(201, "{\"id\":\"media1\",\"url\":\"/api/v1/media/media1\","
                + "\"width\":100,\"height\":100,\"sizeBytes\":128,\"variants\":{}}"));
        RequestBody body = RequestBody.create(new byte[]{1, 2, 3},
                MediaType.get("image/jpeg"));
        MultipartBody.Part file = MultipartBody.Part.createFormData("file", "photo.jpg", body);

        ApiCallResult<com.bethanysbakery.admin.feature.menus.Media> uploaded =
                repository.upload(file);
        assertInstanceOf(ApiCallResult.Success.class, uploaded);
        RecordedRequest uploadRequest = server.takeRequest();
        assertEquals("POST", uploadRequest.getMethod());
        assertEquals("/admin/v1/media", uploadRequest.getTarget());
        assertTrue(uploadRequest.getHeaders().get("Content-Type").startsWith("multipart/form-data"));

        server.enqueue(json(500, "{\"title\":\"Upload unavailable\"}"));
        ApiCallResult<com.bethanysbakery.admin.feature.menus.Media> failedUpload =
                repository.upload(file);
        assertInstanceOf(ApiCallResult.Failure.class, failedUpload);
        assertEquals("Upload unavailable",
                ((ApiCallResult.Failure<com.bethanysbakery.admin.feature.menus.Media>) failedUpload)
                        .getError().getTitle());

        server.enqueue(json(400, "{\"title\":\"Validation failed\",\"detail\":\"Fix fields\","
                + "\"errors\":[{\"field\":\"name\",\"message\":\"Required\"}]}"));
        ApiCallResult<ItemTemplate> failed = repository.create(new ItemTemplateWrite(
                "", null, null, null, List.of(), true, List.of()));
        assertInstanceOf(ApiCallResult.Failure.class, failed);
        assertEquals("name", ((ApiCallResult.Failure<ItemTemplate>) failed).getError()
                .getFieldErrors().get(0).field);
    }

    @Test
    void loadsMediaFromPublicMediaEndpointThroughAdminApiClient() throws Exception {
        server.enqueue(new MockResponse(200, Headers.of("Content-Type", "image/webp"),
                "image-bytes"));

        Response<ResponseBody> response = api.getMedia("media1", 800).execute();

        assertTrue(response.isSuccessful());
        assertEquals("image-bytes", response.body().string());
        RecordedRequest request = server.takeRequest();
        assertEquals("GET", request.getMethod());
        assertEquals("/api/v1/media/media1?size=800", request.getTarget());
    }

    private MockResponse json(int status, String body) {
        return new MockResponse(status, Headers.of("Content-Type", "application/json"), body);
    }

    private String templateJson() {
        return "{\"id\":\"t1\",\"name\":\"Cupcake\",\"active\":true,"
                + "\"allergenTags\":[],\"customizationGroups\":[],\"version\":1}";
    }
}
