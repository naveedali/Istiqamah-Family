import Foundation
import Shared
import StoreKit

/// Optional tips through StoreKit 2. Tips are consumables, so a parent can tip again.
final class StoreKitTips: StoreKitBridge {
    private var products: [String: Product] = [:]
    private var updates: Task<Void, Never>?
    private var listener: ((String) -> Void)?

    func loadTips(productIds: [String], onResult: @escaping ([SupportTip]) -> Void) {
        Task { @MainActor in
            let found = (try? await Product.products(for: productIds)) ?? []
            products = Dictionary(found.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
            onResult(productIds.compactMap { id in
                products[id].map { SupportTip(productId: id, price: $0.displayPrice) }
            })
        }
    }

    func buy(productId: String, onResult: @escaping (TipOutcome) -> Void) {
        Task { @MainActor in
            guard let product = products[productId] else { return onResult(.failed) }
            do {
                switch try await product.purchase() {
                case .success(.verified(let transaction)):
                    await transaction.finish()
                    onResult(.thanks)
                case .success(.unverified):
                    onResult(.failed)
                case .pending:
                    onResult(.pending)
                case .userCancelled:
                    onResult(.cancelled)
                @unknown default:
                    onResult(.failed)
                }
            } catch {
                onResult(.failed)
            }
        }
    }

    func settle(onDone: @escaping () -> Void) {
        Task { @MainActor in
            for await result in Transaction.unfinished {
                await complete(result)
            }
            onDone()
        }
    }

    func listen(listener: @escaping (String) -> Void) {
        self.listener = listener
        updates?.cancel()
        updates = Task { @MainActor in
            for await result in Transaction.updates {
                await complete(result)
            }
        }
    }

    @MainActor
    private func complete(_ result: VerificationResult<Transaction>) async {
        guard case .verified(let transaction) = result else { return }
        await transaction.finish()
        if transaction.revocationDate == nil { listener?(transaction.productID) }
    }
}
