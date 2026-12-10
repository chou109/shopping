package com.neuedu.system.domain;

import lombok.Data;

@Data
public class ShopStorefront {
    private String homeTitle = "";
    private String homeNotice = "";
    private String homeMode = "auto";
    private boolean memberEnabled;
    private String memberTitle = "";
    private String memberThreshold = "";
    private String memberBenefits = "";
    private String memberNotes = "";

    @Data
    public static class Category {
        private Long id;
        private String name;
        private Integer sortOrder = 100;
    }

    @Data
    public static class ProductDisplay {
        private Long categoryId;
        private Integer sortOrder = 100;
        private boolean homeFeatured;
    }
}
