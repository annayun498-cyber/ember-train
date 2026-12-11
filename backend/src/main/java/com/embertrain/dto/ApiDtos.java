package com.embertrain.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class ApiDtos {
    private ApiDtos() {}

    public record CreateGuestRequest(
            @Size(max = 32, message = "昵称长度不能超过 32 个字符")
            String nickname
    ) {}

    public record UpdateDeckRequest(
            @Size(min = 8, max = 8, message = "起始牌组必须固定为 8 张")
            List<@NotBlank(message = "卡牌 ID 不能为空") String> deckIds,
            @Size(max = 64, message = "模块 ID 长度非法")
            String selectedModuleId
    ) {}

    public record StartRunRequest(
            @Min(value = 1, message = "随机种子 seed 必须为正整数")
            Long seed
    ) {}

    public record ActionRequest(
            @NotBlank(message = "操作类型 type 不能为空")
            String type,
            @Min(value = 0, message = "expectedSeq 不能为负数")
            Integer expectedSeq,
            @Min(value = 0, message = "handIndex 不能为负数")
            Integer handIndex,
            Integer optionIndex,
            String choice,
            String upgradeUid
    ) {}
}
