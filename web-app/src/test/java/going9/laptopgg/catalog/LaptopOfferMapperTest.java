package going9.laptopgg.catalog;

import going9.laptopgg.recommendation.LaptopOffer;
import going9.laptopgg.recommendation.Manufacturer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LaptopOfferMapperTest {
    @Test
    void carriesManufacturerIntoOfferWithoutChangingOtherFields() {
        Laptop laptop = new Laptop();
        laptop.setId(7L);
        laptop.setName("삼성전자 갤럭시북");
        laptop.setManufacturer(Manufacturer.SAMSUNG);
        laptop.setIsSupportsPdCharging(true);

        LaptopOffer offer = LaptopOfferMapper.toOffer(laptop);

        assertThat(offer.manufacturer()).isEqualTo(Manufacturer.SAMSUNG);
        assertThat(offer.id()).isEqualTo(7L);
        assertThat(offer.name()).isEqualTo("삼성전자 갤럭시북");
        assertThat(offer.usbCPd()).isTrue();
        assertThat(offer.usbC()).isTrue();
    }
}
