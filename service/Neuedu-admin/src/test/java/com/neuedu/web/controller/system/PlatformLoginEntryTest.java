package com.neuedu.web.controller.system;

import com.neuedu.common.constant.Constants;
import com.neuedu.common.core.domain.AjaxResult;
import com.neuedu.common.core.domain.model.LoginBody;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class PlatformLoginEntryTest {
    @Test
    public void onlyPlatformClientsCanRequestADirectToken() {
        SysLoginController controller = new SysLoginController();
        for (String client : new String[]{"user", "merchant", null, "unknown"}) {
            AjaxResult result = controller.login(new LoginBody(), client);
            assertEquals(403, result.get("code"));
            assertFalse(result.containsKey(Constants.TOKEN));
        }
    }
}
