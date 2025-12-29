package com.wsj.seckill.order.controller;

import com.wsj.seckill.common.dto.ResultDTO;
import com.wsj.seckill.order.entity.Category;
import com.wsj.seckill.order.service.CategoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 商品分类控制器：提供商品分类相关的API接口
 */
@RestController
@RequestMapping("/order/category")
public class CategoryController {
    
    @Autowired
    private CategoryService categoryService;
    
    /**
     * 获取所有一级分类
     * @return 分类列表
     */
    @GetMapping("/top-level")
    public ResultDTO<List<Category>> getTopLevelCategories() {
        try {
            List<Category> categories = categoryService.getTopLevelCategories();
            return ResultDTO.success(categories);
        } catch (Exception e) {
            return ResultDTO.error(500, "获取一级分类失败: " + e.getMessage());
        }
    }
    
    /**
     * 根据父级分类ID获取子分类
     * @param parentId 父级分类ID
     * @return 子分类列表
     */
    @GetMapping("/children/{parentId}")
    public ResultDTO<List<Category>> getChildrenCategories(@PathVariable Long parentId) {
        try {
            List<Category> categories = categoryService.getChildrenCategories(parentId);
            return ResultDTO.success(categories);
        } catch (Exception e) {
            return ResultDTO.error(500, "获取子分类失败: " + e.getMessage());
        }
    }
    
    /**
     * 获取完整的分类树结构
     * @return 分类树
     */
    @GetMapping("/tree")
    public ResultDTO<List<Category>> getCategoryTree() {
        try {
            List<Category> categories = categoryService.getCategoryTree();
            return ResultDTO.success(categories);
        } catch (Exception e) {
            return ResultDTO.error(500, "获取分类树失败: " + e.getMessage());
        }
    }
}