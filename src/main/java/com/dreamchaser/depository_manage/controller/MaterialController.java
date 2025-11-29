package com.dreamchaser.depository_manage.controller;

import com.dreamchaser.depository_manage.exception.MyException;
import com.dreamchaser.depository_manage.pojo.RestResponse;
import com.dreamchaser.depository_manage.security.annotation.RequiredAuthorities;
import com.dreamchaser.depository_manage.service.MaterialService;
import com.dreamchaser.depository_manage.utils.CrudUtil;
import com.dreamchaser.depository_manage.utils.ObjectFormatUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Dreamchaser
 */
@RestController
public class MaterialController {
    @Autowired
    MaterialService materialService;

    @GetMapping("/material")
    public RestResponse findMaterial(@RequestParam Map<String,Object> map){
        return new RestResponse(materialService.findMaterialPByCondition(map),materialService.findCountByCondition(map),200);
    }

    // 新增：材料名称联想（支持按仓库过滤）
    @GetMapping("/material/suggest")
    public RestResponse suggest(@RequestParam(value = "q", required = false) String keyword,
                                @RequestParam(value = "depositoryId", required = false) Integer depositoryId,
                                @RequestParam(value = "typeId", required = false) Integer typeId,
                                @RequestParam(value = "limit", required = false, defaultValue = "10") Integer limit){
        Map<String,Object> map = new HashMap<>();
        if (keyword != null && !keyword.trim().isEmpty()){
            map.put("mname", keyword.trim());
        }
        if (depositoryId != null){
            map.put("depositoryId", depositoryId);
        }
        if (typeId != null){
            map.put("typeId", typeId);
        }
        map.put("size", limit);
        map.put("page", 1);
        java.util.List<com.dreamchaser.depository_manage.pojo.MaterialP> list = materialService.findMaterialPByCondition(map);
        return new RestResponse(list,200,new com.dreamchaser.depository_manage.pojo.StatusInfo("success","success"));
    }

    // 新增：材料单价查询（以当前库存总价/总量近似为单价）
    @GetMapping("/material/unitPrice")
    public RestResponse unitPrice(@RequestParam("mname") String mname,
                                  @RequestParam(value = "depositoryId", required = false) Integer depositoryId,
                                  @RequestParam(value = "quantity", required = false) Double quantity){
        List<com.dreamchaser.depository_manage.entity.Material> mats = materialService.findMaterialAll();
        double unit = 0.0;
        for (com.dreamchaser.depository_manage.entity.Material m : mats){
            if (m == null) continue;
            boolean nameOk = mname.equals(m.getMname());
            boolean depotOk = (depositoryId == null) || (m.getDepositoryId()!=null && m.getDepositoryId().equals(depositoryId));
            if (nameOk && depotOk){ unit = m.getPrice()!=null ? m.getPrice() : 0.0; break; }
        }
        Map<String,Object> data = new HashMap<>();
        data.put("unitPrice", unit);
        if (quantity != null){
            double total = new java.math.BigDecimal(unit).multiply(new java.math.BigDecimal(quantity)).setScale(2, java.math.RoundingMode.HALF_UP).doubleValue();
            data.put("total", total);
        }
        return new RestResponse(data);
    }

    // 解析材料的推荐仓库/类型/单价（按名称模糊匹配，取最新一条）
    @GetMapping("/material/resolve")
    public RestResponse resolve(@RequestParam("mname") String mname){
        Map<String,Object> q = new HashMap<>();
        q.put("mname", mname);
        q.put("size", 1);
        q.put("page", 1);
        java.util.List<com.dreamchaser.depository_manage.pojo.MaterialP> list = materialService.findMaterialPByCondition(q);
        Map<String,Object> data = new HashMap<>();
        if (list != null && !list.isEmpty()){
            com.dreamchaser.depository_manage.pojo.MaterialP p = list.get(0);
            data.put("depositoryId", p.getDepositoryId());
            data.put("typeId", p.getTypeId());
            data.put("unitPrice", p.getPrice());
        }
        return new RestResponse(data);
    }

    @RequiredAuthorities({"系统管理员","仓管员"})
    @PostMapping("/material")
    public RestResponse createMaterial(@RequestBody Map<String, Object> body){
        validateMaterialPayload(body);
        int affected = materialService.insertMaterial(body);
        return new RestResponse(affected, affected, 200);
    }

    @RequiredAuthorities({"系统管理员","仓管员"})
    @PutMapping("/material")
    public RestResponse updateMaterial(@RequestBody Map<String, Object> body){
        if (!body.containsKey("id")) {
            throw new MyException(400, "缺少必要参数: id");
        }
        validateMaterialPayload(body);
        int affected = materialService.updateMaterial(body);
        return new RestResponse(affected, affected, 200);
    }

    private void validateMaterialPayload(Map<String, Object> body)
    {
        if (!body.containsKey("mname") || !body.containsKey("depositoryId")) {
            throw new MyException(400, "缺少必要参数: mname 或 depositoryId");
        }
    }
}
