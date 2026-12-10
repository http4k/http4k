@ExtendWith(RenderStoryboard::class)
class OrderJourneyTest {

    @Test
    fun `a customer orders a flat white`(storyboard: Storyboard) {
        val browser = storyboard.webDriver(coffeeShop())

        storyboard.chapter("Browse the menu") {
            browser.get("http://localhost/")
            browser.snapshot("Today's menu", "Customers see the drinks that are in stock.")
        }

        storyboard.chapter("Place an order") {
            browser.findElement(By.id("order-flat-white")).click()
            browser.findElement(By.id("name")).sendKeys("Ada")
            browser.findElement(By.id("place-order")).click()
            browser.snapshot("Order confirmed", "The ticket number comes back from the orders service.")
        }
    }
}
