package com.bethanysbakery.admin.feature.catalog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.Observer;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.bethanysbakery.admin.core.network.AdminApi;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import mockwebserver3.MockResponse;
import mockwebserver3.MockWebServer;
import mockwebserver3.RecordedRequest;
import okhttp3.Headers;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

@RunWith(AndroidJUnit4.class)
public class CatalogViewModelInstrumentedTest {
    private MockWebServer server;
    private CatalogViewModel viewModel;
    private ExecutorService background;
    private Handler mainHandler;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        AdminApi api = new Retrofit.Builder()
                .baseUrl(server.url("/admin/v1/"))
                .client(new OkHttpClient())
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(AdminApi.class);
        background = Executors.newSingleThreadExecutor();
        mainHandler = new Handler(Looper.getMainLooper());
        CatalogRepository repository = new CatalogRepository(api);
        Executor uiPoster = command -> mainHandler.post(command);
        viewModel = new CatalogViewModel(repository, background, uiPoster::execute);
    }

    @After
    public void tearDown() throws Exception {
        background.shutdownNow();
        server.close();
    }

    @Test
    public void createSendsGroupsAndOptionsInDisplayedOrder() throws Exception {
        server.enqueue(json(201, templateJson()));
        server.enqueue(json(200, "[" + templateJson() + "]"));
        ItemTemplateWrite write = new ItemTemplateWrite("Cupcake", null, null, null,
                Collections.emptyList(), true, Arrays.asList(
                group("First group", "First option", 0),
                group("Second group", "Second option", 1)));

        awaitTransition(() -> viewModel.save(null, write),
                state -> state.editorTemplate != null && !state.saving);

        assertEquals("t1", viewModel.getLastState().editorTemplate.id);
        RecordedRequest create = server.takeRequest();
        assertEquals("POST", create.getMethod());
        assertEquals("/admin/v1/item-templates", create.getTarget());
        String body = create.getBody().utf8();
        int firstGroup = body.indexOf("First group");
        int secondGroup = body.indexOf("Second group");
        int firstOption = body.indexOf("First option");
        int secondOption = body.indexOf("Second option");
        assertTrue(firstGroup >= 0 && secondGroup > firstGroup);
        assertTrue(firstOption >= 0 && secondOption > firstOption);
        assertEquals("GET", server.takeRequest().getMethod());
    }

    @Test
    public void replaceAndDeactivateUseTheirAdminRoutes() throws Exception {
        server.enqueue(json(200, templateJson()));
        server.enqueue(json(200, "[" + templateJson() + "]"));
        awaitTransition(
                () -> viewModel.save("t1", new ItemTemplateWrite("Cupcake", null, null, null,
                        Collections.emptyList(), true, Collections.emptyList())),
                state -> state.editorTemplate != null && !state.saving);
        assertEquals("PUT", server.takeRequest().getMethod());
        assertEquals("GET", server.takeRequest().getMethod());

        server.enqueue(new MockResponse(204, Headers.of(), ""));
        server.enqueue(json(200, "[]"));
        awaitTransition(() -> viewModel.deactivate("t1"),
                state -> !state.loading && state.templates.isEmpty());
        RecordedRequest deactivate = server.takeRequest();
        assertEquals("DELETE", deactivate.getMethod());
        assertEquals("/admin/v1/item-templates/t1", deactivate.getTarget());
        assertEquals("GET", server.takeRequest().getMethod());
        assertTrue(viewModel.getLastState().templates.isEmpty());
    }

    @Test
    public void failedPhotoUploadCanRetryWithoutLosingFormState() throws Exception {
        server.enqueue(json(500, "{\"title\":\"Upload failed\"}"));
        server.enqueue(json(201, "{\"id\":\"media1\",\"url\":\"/api/v1/media/media1\","
                + "\"width\":100,\"height\":100,\"sizeBytes\":3,\"variants\":{}}"));
        MultipartBody.Part part = MultipartBody.Part.createFormData("file", "photo.jpg",
                RequestBody.create(new byte[]{1, 2, 3}, MediaType.get("image/jpeg")));

        awaitTransition(() -> {
            viewModel.markUnsaved(true);
            viewModel.upload(part);
        }, state -> state.uploadError != null);
        assertNotNull(viewModel.getLastState().uploadError);
        assertTrue(viewModel.getLastState().unsaved);

        awaitTransition(() -> viewModel.upload(part),
                state -> state.uploadedMedia != null);
        assertEquals("media1", viewModel.getLastState().uploadedMedia.id);
        RecordedRequest failed = server.takeRequest();
        assertEquals("POST", failed.getMethod());
        assertEquals("/admin/v1/media", failed.getTarget());
        RecordedRequest retried = server.takeRequest();
        assertEquals("POST", retried.getMethod());
        assertEquals("/admin/v1/media", retried.getTarget());
    }

    private CustomizationGroupWrite group(String groupName, String optionName, int sortOrder) {
        return new CustomizationGroupWrite(null, groupName, "SINGLE", false, 0, 1, sortOrder,
                Collections.singletonList(new CustomizationOptionWrite(
                        null, optionName, 0, true, 0)));
    }

    private MockResponse json(int status, String body) {
        return new MockResponse(status, Headers.of("Content-Type", "application/json"), body);
    }

    private String templateJson() {
        return "{\"id\":\"t1\",\"name\":\"Cupcake\",\"active\":true,"
                + "\"allergenTags\":[],\"customizationGroups\":[],\"version\":1}";
    }

    private void awaitTransition(Runnable action,
                                 Predicate<CatalogViewModel.UiState> completed) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicBoolean started = new AtomicBoolean();
        AtomicReference<Observer<CatalogViewModel.UiState>> observerReference =
                new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
            Observer<CatalogViewModel.UiState> observer = state -> {
                if (state.saving || state.uploading || state.loading) started.set(true);
                if (started.get() && completed.test(state)) latch.countDown();
            };
            observerReference.set(observer);
            viewModel.getState().observeForever(observer);
            action.run();
        });
        assertTrue("ViewModel operation did not complete", latch.await(10, TimeUnit.SECONDS));
        InstrumentationRegistry.getInstrumentation().runOnMainSync(
                () -> viewModel.getState().removeObserver(observerReference.get()));
    }
}
