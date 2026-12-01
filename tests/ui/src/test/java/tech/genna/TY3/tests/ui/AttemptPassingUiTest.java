package tech.genna.TY3.tests.ui;

import com.codeborne.selenide.Configuration;
import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.openqa.selenium.json.Json;
import tech.genna.TY3.tests.ui.pages.TestsPage;
import tech.genna.TY3.tests.ui.support.AttemptUiData;
import tech.genna.TY3.tests.ui.support.BrowserSettings;
import java.net.URI;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import static com.codeborne.selenide.Selenide.*;
import static com.codeborne.selenide.Condition.*;
import static com.codeborne.selenide.CollectionCondition.size;
import static com.codeborne.selenide.CollectionCondition.sizeGreaterThanOrEqual;
import static com.codeborne.selenide.WebDriverRunner.getWebDriver;
import static org.junit.jupiter.api.Assertions.*;

@Tag("attempt-passing")
public class AttemptPassingUiTest {
    private static final List<Map<String, Object>> CASES = new ArrayList<>();
    private AttemptUiData data;
    private String caseName;
    private String stage = "setup";
    private String base;
    private boolean passed;
    private boolean previousScreenshots;
    private boolean previousSource;
    private String previousPageLoadStrategy;
    private String previousVerbose;
    private String previousLog;
    private String evidence;

    @BeforeEach
    void prepare(TestInfo info) throws Exception {
        caseName = info.getDisplayName();
        previousPageLoadStrategy = Configuration.pageLoadStrategy;
        previousScreenshots = Configuration.screenshots;
        previousSource = Configuration.savePageSource;
        previousVerbose = System.getProperty("webdriver.chrome.verboseLogging");
        previousLog = System.getProperty("webdriver.chrome.logfile");
        BrowserSettings.configure();
        String configured = System.getenv("UI_PASSING_BASE_URL");
        base = configured == null || configured.isBlank()
                ? System.getProperty("ui.controlledBaseUrl", Configuration.baseUrl) : configured;
        Configuration.baseUrl = AttemptUiData.origin(base);
        Configuration.pageLoadStrategy = "eager";
        Configuration.screenshots = false;
        Configuration.savePageSource = false;
        System.setProperty("webdriver.chrome.verboseLogging", "false");
        System.clearProperty("webdriver.chrome.logfile");
        closeWebDriver();
        stage = "load stand login page";
        open("/login");
        requireLoginPage();
        getWebDriver().manage().timeouts().scriptTimeout(Duration.ofSeconds(45));
        data = new AttemptUiData(base, getWebDriver());
        stage = "prepare isolated data";
        data.create();
        stage = "open isolated session";
        data.installSession(getWebDriver());
        new TestsPage().openPage();
    }

    private String openFromList() {
        stage = "start from quiz list";
        var row = $$("app-tests tbody tr").filterBy(text(data.quizName())).shouldHave(size(1)).first();
        row.$$("button").findBy(exactText("Пройти тест")).click();
        new WebDriverWait(getWebDriver(), Duration.ofSeconds(20)).until(driver ->
                URI.create(driver.getCurrentUrl()).getPath().matches("/attempts/[a-fA-F0-9-]{36}"));
        $("app-attempt h1").shouldHave(exactText("Прохождение теста"));
        return AttemptUiData.attemptId(base, getWebDriver().getCurrentUrl());
    }

    @Test
    @DisplayName("108: change answer, reload and open matching result")
    void changedAnswerSurvivesReloadAndCompletionOpensMatchingResult() throws Exception {
        String id = openFromList();
        stage = "change answer";
        $$("app-attempt fieldset input").shouldHave(sizeGreaterThanOrEqual(2));
        $("app-attempt fieldset input", 0).click();
        $("app-attempt fieldset input", 1).click();
        $("app-attempt fieldset input", 0).shouldNotBe(selected);
        $("app-attempt fieldset input", 1).shouldBe(selected);
        String selectedText = $("app-attempt fieldset label", 1).getText();
        button("Далее").click();
        position(2);
        stage = "reload saved choice";
        refresh();
        position(2);
        assertEquals(id, AttemptUiData.attemptId(base, getWebDriver().getCurrentUrl()));
        button("Назад").click();
        position(1);
        $("app-attempt fieldset input", 1).shouldBe(selected);
        $("app-attempt fieldset input", 0).shouldNotBe(selected);
        stage = "finish confirmation";
        for (int index = 2; index <= 5; index++) { button("Далее").click(); position(index); }
        $("app-attempt fieldset input", 0).click();
        button("Завершить тест").click();
        $(".finish-confirmation h2").shouldHave(exactText("Завершить тест?"));
        $(".finish-confirmation").shouldHave(text("2 из 5"));
        button("Отмена").click();
        $("app-attempt fieldset input", 0).shouldBe(selected);
        button("Завершить тест").click();
        button("Завершить").click();
        stage = "matching result";
        String resultPath = "/attempts/" + id + "/result";
        new WebDriverWait(getWebDriver(), Duration.ofSeconds(30)).until(driver -> URI.create(driver.getCurrentUrl()).getPath().equals(resultPath));
        $(".result h1").shouldHave(exactText("Результат теста"));
        $(".result .subtitle").shouldHave(text(data.quizName()));
        $$(".stats > div").findBy(text("Всего вопросов")).$("dd").shouldHave(exactText("5"));
        $$(".stats > div").findBy(text("Пропущено")).$("dd").shouldHave(exactText("3"));
        $(".result article .selected").shouldHave(exactText(selectedText));
        refresh();
        $(".result h1").shouldHave(exactText("Результат теста"));
        assertEquals(resultPath, URI.create(getWebDriver().getCurrentUrl()).getPath());
        takeSafeScreenshot("result");
        passed = true;
    }

    @Test
    @DisplayName("108: logout prevents access to the active attempt")
    void logoutPreventsReopeningTheAttempt() throws Exception {
        String id = openFromList();
        stage = "logout active attempt";
        $("app-attempt fieldset input", 0).click();
        button("Далее").click();
        position(2);
        $$x("//button[normalize-space()='Выйти']").first().click();
        new WebDriverWait(getWebDriver(), Duration.ofSeconds(15)).until(driver -> URI.create(driver.getCurrentUrl()).getPath().equals("/login"));
        stage = "protected page after logout";
        open("/attempts/" + id);
        requireLoginPage();
        new WebDriverWait(getWebDriver(), Duration.ofSeconds(15)).until(driver -> URI.create(driver.getCurrentUrl()).getPath().equals("/login"));
        $("app-attempt fieldset").shouldNot(exist);
        $(".result .stats").shouldNot(exist);
        assertTrue(((JavascriptExecutor)getWebDriver()).executeScript("return sessionStorage.getItem('exam-ai-session')") == null);
        passed = true;
    }

    private static void requireLoginPage() {
        try { $("#username").shouldBe(visible); }
        catch (AssertionError error) {
            Object surface = ((JavascriptExecutor) getWebDriver()).executeScript("""
                    return {path: location.pathname, title: document.title,
                      inputs: Array.from(document.querySelectorAll('input')).map(x => ({id:x.id,type:x.type,name:x.name,placeholder:x.placeholder})),
                      rootChildren: document.querySelector('app-root')?.childElementCount ?? -1,
                      scripts: Array.from(document.scripts).map(x => x.src ? new URL(x.src).pathname : 'inline')};
                    """);
            throw new AssertionError("Login page is not ready: " + new Json().toJson(surface));
        }
    }

    private static com.codeborne.selenide.SelenideElement button(String text) {
        return $$x("//button").findBy(exactText(text)).shouldBe(visible, enabled);
    }
    private static void position(int number) {
        $("app-attempt .attempt-progress p").shouldHave(exactText("Вопрос " + number + " из 5"));
    }
    private void takeSafeScreenshot(String label) throws Exception {
        Path path = Path.of("build/reports/attempt-passing", UUID.randomUUID() + "-" + label + ".png");
        Files.createDirectories(path.getParent());
        Files.write(path, ((TakesScreenshot)getWebDriver()).getScreenshotAs(OutputType.BYTES));
        evidence = path.toString();
    }

    @AfterEach
    void finish() throws Exception {
        boolean cleanup = false;
        try {
            if (data != null) data.cleanup();
            cleanup = true;
        } finally {
            closeWebDriver();
            Configuration.pageLoadStrategy = previousPageLoadStrategy;
            Configuration.screenshots = previousScreenshots;
            Configuration.savePageSource = previousSource;
            restore("webdriver.chrome.verboseLogging", previousVerbose);
            restore("webdriver.chrome.logfile", previousLog);
            var record = new LinkedHashMap<String, Object>();
            record.put("case", caseName);
            record.put("result", passed && cleanup ? "PASSED" : "FAILED");
            record.put("stage", stage);
            record.put("baseUrl", data == null ? "not initialized" : base);
            record.put("cleanup", cleanup);
            record.put("preparationRequests", data == null ? List.of() : data.requests());
            if (evidence != null) record.put("screenshot", evidence);
            CASES.add(record);
        }
    }
    private static void restore(String key, String value) {
        if (value == null) System.clearProperty(key); else System.setProperty(key, value);
    }

    @AfterAll
    static void report() throws Exception {
        Path path = Path.of("build/reports/attempt-passing/summary.json");
        Files.createDirectories(path.getParent());
        Files.writeString(path, new Json().toJson(Map.of("task", "tpivt6_26-108",
                "standVersion", System.getenv().getOrDefault("UI_PASSING_VERSION", "not specified"),
                "finishedAt", Instant.now().toString(), "cases", CASES)));
    }
}
