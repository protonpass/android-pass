/*
 * Copyright (c) 2026 Proton AG
 * This file is part of Proton AG and Proton Pass.
 *
 * Proton Pass is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Pass is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Pass.  If not, see <https://www.gnu.org/licenses/>.
 */

package proton.android.pass.payments.impl

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import me.proton.android.payment.exception.PaymentException
import me.proton.android.payment.product.model.BillingCycle
import me.proton.android.payment.product.model.BillingRecurrence
import me.proton.android.payment.product.model.Money
import me.proton.android.payment.product.model.Offer
import me.proton.android.payment.product.model.PricingPeriod
import me.proton.android.payment.product.model.Product
import me.proton.android.payment.exception.PaymentExceptionCode
import me.proton.android.payment.purchase.model.ReconciledPurchase
import me.proton.android.payment.purchase.model.SessionState
import org.junit.Test
import proton.android.pass.payments.api.PaymentOffer
import proton.android.pass.payments.api.PaymentPricingPhase
import proton.android.pass.payments.api.PaymentProduct
import proton.android.pass.payments.api.PaymentSessionState
import proton.android.pass.payments.api.ReconciledPayment

class PaymentsImplTest {

    @Test
    fun `maps all payment session states`() = runTest {
        val storeError = PaymentException.StoreError(PaymentExceptionCode.STORE_INTERNAL, IllegalStateException())
        val networkError = PaymentException.NetworkError(PaymentExceptionCode.NETWORK_INTERNAL, IllegalStateException())
        val purchase = ReconciledPurchase(
            orderId = "order-id",
            planId = "pass_plus",
            title = "Pass Plus"
        )
        val observeSessionState = FakeObserveSessionState(
            flowOf(
                SessionState.Idle,
                SessionState.Purchasing.InFlight.Purchasing,
                SessionState.Purchasing.Terminal.Canceled,
                SessionState.Reconciling.Terminal.PendingAccountCreation,
                SessionState.Reconciling.Terminal.Success(purchase),
                SessionState.Purchasing.Terminal.Failure(storeError),
                SessionState.Purchasing.Terminal.Failure(networkError),
                SessionState.Reconciling.Terminal.Failure(storeError),
                SessionState.Reconciling.Terminal.Failure(networkError)
            )
        )
        val instance = PaymentsImpl(
            getPaymentProducts = FakeGetProducts(),
            purchaseProduct = FakePurchaseProduct(),
            observePaymentSessionState = observeSessionState
        )

        assertThat(instance.observeSessionState().toList()).containsExactly(
            PaymentSessionState.Idle,
            PaymentSessionState.Processing,
            PaymentSessionState.Idle,
            PaymentSessionState.Failure(isStoreError = false),
            PaymentSessionState.Reconciled(
                ReconciledPayment(planId = "pass_plus", orderId = "order-id")
            ),
            PaymentSessionState.Failure(isStoreError = true),
            PaymentSessionState.Failure(isStoreError = false),
            PaymentSessionState.Failure(isStoreError = true),
            PaymentSessionState.Failure(isStoreError = false)
        ).inOrder()
    }

    @Test
    fun `maps pricing period cycles to ISO period strings`() = runTest {
        val product = Product(
            id = "pass_plus",
            title = "Pass Plus",
            description = "",
            offers = listOf(
                Offer.NonDiscounted(
                    tags = emptyList(),
                    token = "token",
                    pricingPeriods = listOf(
                        pricingPeriod(amount = 499, formattedAmount = "$4.99", cycle = BillingCycle.Month(1)),
                        pricingPeriod(amount = 4_799, formattedAmount = "$47.99", cycle = BillingCycle.Year(1))
                    )
                )
            ),
            entitlements = emptyList(),
            planId = "pass_plus"
        )
        val instance = PaymentsImpl(
            getPaymentProducts = FakeGetProducts(listOf(product)),
            purchaseProduct = FakePurchaseProduct(),
            observePaymentSessionState = FakeObserveSessionState()
        )

        val result = instance.getProducts().getOrThrow()

        assertThat(result).containsExactly(
            PaymentProduct(
                id = "pass_plus",
                offers = listOf(
                    PaymentOffer(
                        token = "token",
                        isDiscounted = false,
                        pricingPhases = listOf(
                            PaymentPricingPhase(
                                amount = 499,
                                currency = "USD",
                                formattedAmount = "$4.99",
                                period = "P1M"
                            ),
                            PaymentPricingPhase(
                                amount = 4_799,
                                currency = "USD",
                                formattedAmount = "$47.99",
                                period = "P1Y"
                            )
                        )
                    )
                )
            )
        )
    }

    private fun pricingPeriod(
        amount: Long,
        formattedAmount: String,
        cycle: BillingCycle
    ) = PricingPeriod(
        price = Money(amount = amount, formattedAmount = formattedAmount, currency = "USD"),
        cycle = cycle,
        recurrence = BillingRecurrence.Infinite
    )
}
