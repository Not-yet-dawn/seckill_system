package com.wsj.seckill.order.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.wsj.seckill.order.entity.Category;
import com.wsj.seckill.order.mapper.CategoryMapper;
import com.wsj.seckill.order.service.CategoryService;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 商品分类服务实现类
 */
@DubboService
@Service
public class CategoryServiceImpl implements CategoryService {
    
    @Autowired
    private CategoryMapper categoryMapper;
    
    @Override
    public List<Category> getTopLevelCategories() {
        QueryWrapper<Category> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("parent_id", 0).eq("status", 1).orderByAsc("sort_order");
        return categoryMapper.selectList(queryWrapper);
    }
    
    @Override
    public List<Category> getChildrenCategories(Long parentId) {
        QueryWrapper<Category> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("parent_id", parentId).eq("status", 1).orderByAsc("sort_order");
        return categoryMapper.selectList(queryWrapper);
    }
    
    @Override
    public List<Category> getCategoryTree() {
        // 获取所有启用的分类
        QueryWrapper<Category> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("status", 1).orderByAsc("level").orderByAsc("sort_order");
        List<Category> allCategories = categoryMapper.selectList(queryWrapper);
        
        // 构建分类树
        return buildCategoryTree(allCategories, 0L);
    }
    
    /**
     * 构建分类树结构
     * @param categories 所有分类
     * @param parentId 父级ID
     * @return 分类树
     */
    private List<Category> buildCategoryTree(List<Category> categories, Long parentId) {
        return categories.stream()
                .filter(category -> parentId.equals(category.getParentId()))
                .peek(category -> {
                    // 递归构建子分类树
                    List<Category> children = buildCategoryTree(categories, category.getId());
                    category.setChildren(children);
                })
                .collect(Collectors.toList());
    }
}