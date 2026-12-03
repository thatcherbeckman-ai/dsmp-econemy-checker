package dev.dsmp.economy.design;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Removal is verified against both compiled sources and the delivered JAR. */
class RemovedFeaturesTest {
    @Test void removedInventoryAndPaymentRuntimeClassesCannotBeLoaded(){
        for(String type:new String[]{"payguard.PayGuard","payguard.PayRequest","payguard.PaymentGate","ui.PayConfirmationScreen","ui.InventoryThemesScreen","inventory.InventoryThemes","inventory.InventoryThemeStore","inventory.InventoryPainter","mixin.InventoryScreenThemeMixin"})
            assertThrows(ClassNotFoundException.class,()->Class.forName("dev.dsmp.economy."+type,false,getClass().getClassLoader()),type);
    }
    @Test void settingSearchDoesNotOfferRemovedInventoryRoute(){assertTrue(SettingSearch.find("inventory").isEmpty());assertTrue(SettingSearch.find("").stream().noneMatch(i->i.target().equals("inventory")));assertFalse(SettingSearch.find("holiday").isEmpty());}
}
