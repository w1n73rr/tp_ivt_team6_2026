package tech.genna.TY3.tests.ui;

import com.codeborne.selenide.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.Keys;
import tech.genna.TY3.tests.ui.pages.RegisterPage;
import tech.genna.TY3.tests.ui.support.BrowserSettings;
import java.util.UUID;
import static com.codeborne.selenide.Selenide.*;
import static com.codeborne.selenide.WebDriverRunner.getWebDriver;
import static com.codeborne.selenide.Condition.*;
import static com.codeborne.selenide.CollectionCondition.size;
import static org.junit.jupiter.api.Assertions.*;

class DashboardMvpUiTest {
    private final boolean screenshots = Configuration.screenshots;
    private final boolean saveSource = Configuration.savePageSource;
    @AfterEach void close() {
        closeWebDriver();
        Configuration.screenshots = screenshots;
        Configuration.savePageSource = saveSource;
    }

    @Test void mainPageRoutesKeyboardMobileAndMaterialTiming() throws Exception {
        BrowserSettings.configure();
        System.setProperty("webdriver.chrome.verboseLogging", "false");
        System.setProperty("webdriver.chrome.logfile", System.getProperty("os.name").startsWith("Windows") ? "NUL" : "/dev/null");
        Configuration.screenshots = false;
        Configuration.savePageSource = false;
        String user = "qa_mvp_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        new RegisterPage().openPage().register(user, user + "@example.com", UUID.randomUUID() + "Aa1!");
        $("h1").shouldHave(exactText("Здравствуйте!"));
        Configuration.screenshots = true;
        $$(".actions a").shouldHave(size(4));
        for (String text : new String[]{"Уведомления", "тренировк", "успеваемость", "Пройдено тестов", "Изучено вопросов"}) {
            assertFalse($("main").text().toLowerCase().contains(text.toLowerCase()), text);
        }
        $$(".stats strong").shouldHave(size(4));
        $$(".stats strong").forEach(count -> count.shouldHave(exactText("0")));
        $$(".days li").shouldHave(size(7));
        screenshot("155-after-desktop");
        $(".actions a[href='/materials/upload']").click();
        $("h1").shouldHave(exactText("Загрузка материала"));
        open("/dashboard");
        $(".actions a[href='/tests']").click();
        $("h1").shouldHave(exactText("Тесты"));
        open("/dashboard");
        $x("//section[@class='actions']//a[.//b[.='Создать тест']]").click();
        $("h1").shouldHave(exactText("Мои материалы"));
        for (int i = 0; i < 3; i++) {
            open("/dashboard");
            double start = ((Number) executeJavaScript("return performance.now()" )).doubleValue();
            $(".actions a[href='/materials']").click();
            $(".list-head").shouldBe(visible);
            double end = ((Number) executeJavaScript("return performance.now()" )).doubleValue();
            System.out.printf("MVP155 materials empty list run %d: %.0f ms%n", i + 1, end - start);
        }
        open("/dashboard");
        getWebDriver().manage().window().setSize(new Dimension(390, 844));
        $$(".actions a").forEach(a -> a.shouldBe(visible));
        assertTrue((Boolean)executeJavaScript("return document.documentElement.scrollWidth <= innerWidth"));
        screenshot("155-after-mobile");
        $(".actions a").getWrappedElement().sendKeys(Keys.ENTER);
        $("h1").shouldHave(exactText("Мои материалы"));
        $(".logout").click();
        $("#username").shouldBe(visible);
        open("/dashboard");
        $("#username").shouldBe(visible);
        $("nav[aria-label='Разделы приложения']").shouldNot(exist);
    }
}
