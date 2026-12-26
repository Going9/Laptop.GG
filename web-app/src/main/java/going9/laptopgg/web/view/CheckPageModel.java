package going9.laptopgg.web.view;

import going9.laptopgg.catalog.PublicCatalogCard;
import going9.laptopgg.web.CheckForm;

import java.util.List;

public record CheckPageModel(
        CheckForm form,
        boolean searched,
        List<PublicCatalogCard> candidates,
        CheckResultView result,
        List<String> errors,
        ProductCardView chosenProduct,
        String step
) {
    public record ProductCardView(
            Long id,
            String name,
            String imageUrl,
            String metaLine,
            Integer priceWon,
            boolean windowsCostSeparate
    ) {
    }

    public record CheckResultView(
            String verdict,
            String verdictLabel,
            Long targetId,
            String targetName,
            Integer targetPriceWon,
            String conditionLine,
            RecommendationPickView evaluated,
            List<NoteView> passed,
            List<NoteView> warnings,
            List<NoteView> unknowns,
            List<String> sellerQuestions,
            ProductCardView betterOption,
            boolean purchasable,
            String purchaseUrl,
            ProductCardView product,
            String recommendationUrl
    ) {
    }
}
