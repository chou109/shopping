package com.neuedu.system.service;

import com.neuedu.common.exception.ServiceException;
import com.neuedu.system.domain.Category;
import com.neuedu.system.domain.CategoryTreeNode;
import com.neuedu.system.mapper.CategoryMapper;
import com.neuedu.system.service.impl.CategoryServiceImpl;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class PlatformCategoryTest {
    private Category category(long id, long parent, int hot) {
        Category category = new Category();
        category.setId(id);
        category.setParentId(parent);
        category.setHotFlag(hot);
        category.setSortOrder(id);
        return category;
    }

    private final CategoryMapper mapper = (CategoryMapper) Proxy.newProxyInstance(
            CategoryMapper.class.getClassLoader(), new Class<?>[]{CategoryMapper.class}, (proxy, method, args) -> {
                switch (method.getName()) {
                    case "selectCategoryTreeNodes":
                        return Arrays.asList(category(1, 0, 0), category(2, 0, 1), category(3, 1, 0),
                                category(4, 1, 1), category(5, 99, 0));
                    case "lockCategory": return category((Long) args[0], 1, 0);
                    case "countProductsByCategoryId": return 2;
                    default: throw new AssertionError("Unexpected write or query: " + method.getName());
                }
            });
    private final CategoryServiceImpl categories = new CategoryServiceImpl(mapper);

    @Test
    public void categoryWithProductsCannotBeRemoved() {
        try {
            categories.deleteCategoryById(3L);
            fail("Still referenced by two products");
        } catch (ServiceException ex) {
            assertTrue(ex.getMessage().contains("2 件商品"));
        }
    }

    @Test(expected = ServiceException.class)
    public void cannotMoveParentBelowItsChild() {
        categories.updateCategory(category(1, 3, 0));
    }

    @Test
    public void hotCategoriesLeadEachLevelAndDisabledBranchesStayHidden() {
        List<CategoryTreeNode> tree = categories.buildCategoryTree();
        assertEquals(2, tree.size());
        assertEquals(Long.valueOf(2), tree.get(0).getId());
        assertEquals(Long.valueOf(4), tree.get(1).getChildren().get(0).getId());
    }
}
