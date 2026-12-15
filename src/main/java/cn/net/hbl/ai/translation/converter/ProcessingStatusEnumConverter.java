package cn.net.hbl.ai.translation.converter;

import cn.net.hbl.ai.translation.enums.ProcessingStatusEnum;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class ProcessingStatusEnumConverter extends EnumConverter<ProcessingStatusEnum> {
    public ProcessingStatusEnumConverter() {
        super(ProcessingStatusEnum.class);
    }
}