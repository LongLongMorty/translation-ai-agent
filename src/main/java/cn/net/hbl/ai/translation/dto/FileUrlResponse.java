package cn.net.hbl.ai.translation.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 文件URL响应
 *
 * @author hbl
 * @version 1.0.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FileUrlResponse {
    /**
     * 文件URL
     */
    private String url;

    /**
     * 文件名
     */
    private String filename;
}