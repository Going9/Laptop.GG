package going9.laptopgg.application.laptop

import going9.laptopgg.application.comment.CommentResult
import going9.laptopgg.application.comment.port.CommentQueryPort
import going9.laptopgg.application.common.InvalidCommandException
import going9.laptopgg.application.common.ResourceNotFoundException
import going9.laptopgg.application.common.port.ApplicationTransactionPort
import going9.laptopgg.application.laptop.port.LaptopPort
import going9.laptopgg.application.laptop.port.PriceRecord
import java.time.Instant

interface GetLaptopDetailPageUseCase {
    fun get(laptopId: Long): LaptopDetailPageResult
}

internal class DefaultGetLaptopDetailPageUseCase(
    private val laptopPort: LaptopPort,
    private val commentQueryPort: CommentQueryPort,
    private val transactionPort: ApplicationTransactionPort,
) : GetLaptopDetailPageUseCase {
    override fun get(laptopId: Long): LaptopDetailPageResult {
        validateLaptopId(laptopId)
        return transactionPort.read {
            val laptop = laptopPort.findDetailById(laptopId) ?: throw ResourceNotFoundException("Laptop", laptopId)
            LaptopDetailPageResult(
                laptopDetail = laptop.toLaptopDetailResult(),
                comments = commentQueryPort.findAllByLaptopId(laptopId).map { comment ->
                    CommentResult(
                        id = comment.id,
                        author = comment.author,
                        content = comment.content,
                    )
                },
                priceHistory = laptop.affiliateUrl?.let { laptopPort.findPriceHistory(laptopId, it) }.orEmpty(),
                priceCheckedAt = laptop.priceCheckedAt,
            )
        }
    }

    private fun validateLaptopId(laptopId: Long) {
        if (laptopId <= 0) {
            throw InvalidCommandException("laptopId must be positive.")
        }
    }
}

data class LaptopDetailPageResult(
    val laptopDetail: LaptopDetailResult,
    val comments: List<CommentResult>,
    val priceHistory: List<PriceRecord> = emptyList(),
    val priceCheckedAt: Instant? = null,
)
