package com.dreamchaser.depository_manage.controller;

import com.dreamchaser.depository_manage.pojo.RestResponse;
import com.dreamchaser.depository_manage.security.annotation.RequiredAuthorities;
import com.dreamchaser.depository_manage.service.MaterialTypeService;
import com.dreamchaser.depository_manage.utils.CrudUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class MaterialTypeController {
    @Autowired
    MaterialTypeService materialTypeService;

    @RequiredAuthorities({"系统管理员"})
    @PostMapping("/materialType")
    public RestResponse insertMaterialType(@RequestBody Map<String,Object> map){
        return CrudUtil.postHandle(materialTypeService.insertMaterialType(map),1);
    }

    @RequiredAuthorities({"系统管理员"})
    @PutMapping("/materialType")
    public RestResponse updateMaterialType(@RequestBody Map<String,Object> map){
        return CrudUtil.putHandle(materialTypeService.updateMaterialType(map),1);
    }

    @RequiredAuthorities({"系统管理员"})
    @DeleteMapping("/materialType")
    public RestResponse deleteMaterialType(@RequestParam("id") int id){
        return CrudUtil.deleteHandle(materialTypeService.deleteMaterialTypeById(id),1);
    }

    // 分类列表对所有已登录用户开放，便于仓管员/员工在申请表单中选择
    @RequiredAuthorities({"系统管理员","仓管员"})
    @GetMapping("/materialType")
    public RestResponse listMaterialTypes(@RequestParam Map<String,Object> map){
        java.util.List<java.util.Map<String,Object>> list = materialTypeService.findByCondition(map);
        return new RestResponse(list, list.size(), 200);
    }
}
