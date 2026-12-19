package com.neuedu.system.demoai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.demoai.MerchantCopyController.Copy;
import com.neuedu.system.demoai.MerchantCopyController.CopyInput;
import com.neuedu.system.demoai.assistant.GogoAssistantService;
import com.neuedu.system.domain.Shop;
import com.neuedu.system.service.impl.MerchantShopAccess;
import org.junit.Test;

import static org.junit.Assert.*;

public class MerchantCopyControllerTest {
    private CopyInput input() {
        CopyInput facts = new CopyInput();
        facts.setName("旅行杯");
        facts.setSpecifications("容量 350ml，杯身重 219.5g");
        facts.validate();
        return facts;
    }

    @Test
    public void separateSuggestionsUseSuppliedNumbers() {
        Copy result = MerchantCopyController.parse("简要描述：旅行随身杯\r\n\r\n商品说明：容量 350ml，杯身重 219.5g。", input());
        assertEquals("旅行随身杯", result.getSubTitle());
        assertEquals("容量 350ml，杯身重 219.5g。", result.getDetail());
    }

    @Test
    public void rejectsUnknownNumbersPromisesOrPartialDrafts() {
        for (String text : new String[]{"单行", "标题\n", "旅行杯\n容量 50ml", "旅行杯\n杯身 219g",
                "标题\n全网最低", "标题\n<script>测试</script>"}) {
            try {
                MerchantCopyController.parse(text, input());
                fail("Unusable copy accepted");
            } catch (ServiceException expected) {
                assertFalse(expected.getMessage().contains(text));
            }
        }
    }

    @Test(expected = ServiceException.class)
    public void nameAloneIsInsufficient() {
        CopyInput facts = new CopyInput();
        facts.setName("旅行杯");
        facts.setNotes("  ");
        facts.validate();
    }

    @Test(expected = ServiceException.class)
    public void overlongNotesAreRejected() {
        CopyInput facts = input();
        facts.setNotes(new String(new char[301]).replace('\0', 'a'));
        facts.validate();
    }

    @Test(expected = ServiceException.class)
    public void inactiveShopDoesNotCallModel() {
        MerchantShopAccess shops = new MerchantShopAccess(null) {
            @Override public Shop requireShop() { Shop shop = new Shop(); shop.setStatus(0); return shop; }
        };
        new MerchantCopyController(shops, null).suggest(input());
    }

    @Test(expected = ServiceException.class)
    public void discardsDraftWhenBindingChangedInFlight() {
        MerchantShopAccess shops = new MerchantShopAccess(null) {
            long id;
            @Override public Shop requireShop() {
                Shop shop = new Shop();
                shop.setStatus(1);
                shop.setId(++id);
                return shop;
            }
        };
        GogoAssistantService assistant = new GogoAssistantService(new ObjectMapper(), null, null, null, null) {
            @Override public String draft(String task, Object facts, int maxChars) { return "随身杯\n容量 350ml。"; }
        };
        new MerchantCopyController(shops, assistant).suggest(input());
    }
}
