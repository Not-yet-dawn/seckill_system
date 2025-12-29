package com.wsj.seckill.order.service;

import com.wsj.seckill.order.entity.Category;

import java.util.List;

/**
 * 商品分类服务接口
 */
public interface CategoryService {
    
    /**
     * 获取所有一级分类
     * @return 分类列表
     */
    List<Category> getTopLevelCategories();
    
    /**
     * 根据父级分类ID获取子分类
     * @param parentId 父级分类ID
     * @return 子分类列表
     */
    List<Category> getChildrenCategories(Long parentId);
    
    /**
     * 获取完整的分类树结构
     * @return 分类树
     */
    List<Category> getCategoryTree();
}