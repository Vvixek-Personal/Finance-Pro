package com.agon.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rUS-w393dp-h852dp-port-xxhdpi", sdk = [35])
class FinanceScreenTest {
    @get:Rule(order=0) val storage = object : org.junit.rules.ExternalResource() {
        override fun before() {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
            com.agon.app.data.FinanceDatabase.closeForTest()
            app.deleteDatabase(com.agon.app.data.DATABASE_NAME)
            app.getDatabasePath(com.agon.app.data.DATABASE_NAME).parentFile?.listFiles()?.filter{it.name.startsWith(com.agon.app.data.DATABASE_NAME)}?.forEach{it.delete()}
            app.getSharedPreferences(com.agon.app.data.AppSettingsManager.PREFS_NAME,0).edit().clear().commit()
            com.agon.app.data.AppSettingsManager.resetInstanceForTesting()
        }
        override fun after() {
            com.agon.app.data.FinanceDatabase.closeForTest()
            com.agon.app.data.AppSettingsManager.resetInstanceForTesting()
        }
    }
    @get:Rule(order=1) val ui = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) {
        ui.waitUntil(timeoutMillis = 15000) { ui.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        ui.waitForIdle()
    }

    private fun snap(name: String) {
        ui.mainClock.advanceTimeBy(1200)
        ui.waitForIdle()
        val dir = File("build/preview").apply { mkdirs() }
        if(name in listOf("home","compact")){
            ui.onNodeWithText("Couldn’t complete that change. Please try again.").assertDoesNotExist()
            val failures=org.robolectric.shadows.ShadowLog.getLogsForTag("Schedule").filter{it.throwable!=null}
            org.junit.Assert.assertTrue(failures.joinToString { it.msg+it.throwable?.message }, failures.isEmpty())
        }
        ui.runOnUiThread {
            WindowInspector.getGlobalWindowViews().forEachIndexed { i, view ->
                if (view.width == 0 || view.height == 0) return@forEachIndexed
                val bitmap = Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                File(dir,"$name-$i.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                bitmap.recycle()
            }
        }
    }

    @Test
    @Config(qualifiers="en-rUS-w360dp-h740dp-port-xhdpi", sdk=[34])
    fun compactQuickActionsAndDarkTheme() {
        waitFor("Starbucks")
        snap("compact")
        ui.onNodeWithText("Alex Morgan").assertExists()
        for (shortcut in listOf("Accounts", "Budgets", "Goals", "Bills")) {
            ui.onNodeWithText(shortcut).performClick()
            ui.waitForIdle()
            snap(shortcut)
            ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
            waitFor("Starbucks")
        }
        ui.onNodeWithContentDescription("Settings").performClick()
        ui.waitForIdle()
        snap("settings")
        ui.onNodeWithText("Appearance & motion").performScrollTo().performClick()
        waitFor("Dark")
        ui.onNodeWithText("Dark").performClick()
        snap("preferences")
        repeat(2) {
            ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
            ui.waitForIdle()
        }
        waitFor("Starbucks")
        snap("night")
        fun switchTo(code: String) {
            ui.onNodeWithContentDescription("Settings").performClick()
            ui.waitForIdle()
            ui.onNodeWithTag("search_field").performScrollTo().performTextReplacement("curr")
            ui.onNodeWithText("Currency").performClick()
            ui.waitForIdle()
            ui.onNodeWithTag("search_field").performClick().performTextReplacement(code)
            ui.onNodeWithTag("currency_item_$code").performClick()
            ui.waitForIdle()
            repeat(2) {
                ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
                ui.waitForIdle()
            }
        }
        switchTo("USD")
        waitFor("Starbucks")
        ui.onNodeWithText("−$0.08").assertExists()
        ui.onNodeWithText("Accounts").performClick()
        waitFor("Bank · USD")
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.waitForIdle()
        switchTo("INR")
        waitFor("₹24,850.60")
        ui.onNodeWithText("−₹6.50").assertExists()
        ui.onNodeWithText("Analytics").performClick()
        waitFor("₹498.87")
        ui.onAllNodes(hasText("$",substring=true)).assertCountEquals(0)
        ui.onNodeWithText("Home").performClick()
        goalDepositUsesTheAmountPadBeforeAccountSelection()
    }

    private fun goalDepositUsesTheAmountPadBeforeAccountSelection() {
        waitFor("Starbucks")
        ui.onNodeWithText("Goals").performClick()
        waitFor("New laptop")
        ui.onNodeWithTag("deposit_-2").performClick()
        waitFor("Continue")
        ui.onNodeWithText("From").assertDoesNotExist()
        ui.onNodeWithText("Continue").assertIsNotEnabled()
        snap("goal-pad")
        for (key in "20.25") ui.onNodeWithTag("amount_key_$key").performClick()
        ui.onNodeWithText("Continue").performClick()
        waitFor("After deposit")
        ui.onNodeWithText("From").assertExists()
        ui.onNodeWithText("₹800.25").assertExists()
        snap("goal-review")
        ui.onNodeWithTag("confirm_savings").performClick()
        waitFor("₹2,650.25")
        ui.onNodeWithText("New laptop").performClick()
        waitFor("Continue")
        ui.onNodeWithText("Withdraw").performClick()
        ui.onNodeWithTag("transaction_amount").performTextInput("999")
        ui.onNodeWithText("Continue").performClick()
        waitFor("To")
        ui.onNodeWithTag("confirm_savings").assertIsNotEnabled()
        ui.onNodeWithContentDescription("Edit amount").performClick()
        waitFor("Continue")
        ui.onNodeWithTag("transaction_amount").performTextReplacement("20.25")
        ui.onNodeWithText("Continue").performClick()
        waitFor("After withdrawal")
        ui.onNodeWithTag("confirm_savings").performClick()
        waitFor("₹2,630.00")
        ui.onNodeWithContentDescription("Manage New laptop").performClick()
        waitFor("Latest deposits & withdrawals")
        ui.onNodeWithText("From Checking").assertExists()
        ui.onNodeWithText("To Checking").assertExists()
        ui.onAllNodesWithText("₹20.25").assertCountEquals(2)
        ui.onNodeWithText("+₹20.25").assertDoesNotExist()
        ui.onNodeWithText("−₹20.25").assertDoesNotExist()
        snap("goal-activity")
    }

    @Test fun openNavigateAndRecord() {
        waitFor("Starbucks")
        snap("home")
        ui.onNodeWithText("Activity").performClick()
        ui.waitForIdle()
        snap("ledger")
        ui.onNodeWithText("Analytics").performClick()
        ui.waitForIdle()
        snap("analytics")
        ui.onNodeWithText("Calendar").performClick()
        ui.waitForIdle()
        snap("calendar")
        ui.onNodeWithText("Home").performClick()
        ui.waitForIdle()
        ui.onNodeWithTag("add_transaction").performClick()
        waitFor("New transaction")
        snap("new")
        ui.onNodeWithText("Payee or description").assertDoesNotExist()
        ui.onNodeWithText("Continue").assertIsNotEnabled()
        ui.onNodeWithText("Exchange").assertExists()
        for(key in "23.44")ui.onNodeWithTag("amount_key_$key").performClick()
        ui.onNodeWithText("Continue").performClick()
        waitFor("Payee or description")
        snap("entry-details")
        ui.onNodeWithTag("transaction_name").performClick().performTextInput("Book shop")
        ui.onNodeWithTag("transaction_note").performClick().performTextInput("Reading #work")
        ui.onNodeWithContentDescription("Edit amount").performClick()
        waitFor("Continue")
        ui.onNodeWithText("Continue").performClick()
        waitFor("Reading #work")
        ui.onNodeWithText("Save expense").performClick()
        waitFor("Book shop")
        waitFor("₹24,827.16")
        snap("updated")
        ui.onNodeWithText("Book shop").performClick()
        waitFor("Edit")
        snap("detail")
        ui.onNodeWithText("Edit").performClick()
        waitFor("Edit transaction")
        ui.onNodeWithTag("transaction_amount").performTextReplacement("8.25")
        ui.onNodeWithText("Save changes").performClick()
        waitFor("₹24,842.35")
        ui.onNodeWithText("Book shop").performClick()
        waitFor("Delete transaction")
        ui.onNodeWithText("Delete transaction").performClick()
        waitFor("Delete")
        ui.onNodeWithText("Delete").performClick()
        waitFor("₹24,850.60")
        ui.onNodeWithText("Book shop").assertDoesNotExist()
        ui.onNodeWithText("Undo").performClick()
        waitFor("₹24,842.35")
        ui.onNodeWithText("Alex Morgan").performClick()
        waitFor("Remove sample data")
        ui.onNodeWithText("Remove sample data").performScrollTo().performClick()
        waitFor("Remove")
        ui.onNodeWithText("Remove").performClick()
        waitFor("My profile")
        waitFor("−₹8.25")
        ui.onNodeWithText("Starbucks").assertDoesNotExist()
        ui.onNodeWithText("Book shop").assertExists()

        ui.onNodeWithText("Accounts").performClick()
        waitFor("Add account")
        ui.onNodeWithText("Add account").performClick()
        waitFor("New account")
        ui.onNodeWithText("Account name").performClick().performTextInput("Daily wallet")
        ui.onNodeWithText("Opening balance (INR)").performClick().performTextInput("₹1,250.50")
        ui.onNodeWithText("Save account").performClick()
        waitFor("Daily wallet")
        waitFor("₹1,242.25")
        ui.onNodeWithText("Transfer").performClick()
        waitFor("Continue")
        ui.onNodeWithTag("transaction_amount").performTextInput("12.30")
        ui.onNodeWithText("Continue").performClick()
        waitFor("Save exchange")
        ui.onNodeWithContentDescription("Swap accounts").performClick()
        ui.onNodeWithText("Save exchange").performClick()
        waitFor("Exchange saved")
        ui.onNodeWithText("₹1,242.25").assertExists()
        ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("Cash → Checking")
        ui.onNodeWithText("₹12.30").assertExists()
        ui.onNodeWithText("Activity").performClick()
        ui.waitForIdle()
        ui.onNodeWithText("Transfers").performClick()
        waitFor("Cash → Checking")
        ui.onAllNodesWithText("₹12.30").assertCountEquals(1)
        ui.onNodeWithText("+₹12.30").assertDoesNotExist()
        ui.onNodeWithText("−₹12.30").assertDoesNotExist()
        snap("transfers")
        ui.onNodeWithText("Cash → Checking").performClick()
        waitFor("Delete transfer")
        ui.onNodeWithText("Cash").assertExists()
        ui.onNodeWithText("Checking").assertExists()
        snap("transfer-detail")
    }
}
