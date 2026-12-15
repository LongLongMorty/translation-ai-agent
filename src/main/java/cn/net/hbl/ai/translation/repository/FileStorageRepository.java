package cn.net.hbl.ai.translation.repository;

import cn.net.hbl.ai.translation.entity.FileStorage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * 文件存储持久层接口
 */
@Repository
public interface FileStorageRepository extends JpaRepository<FileStorage, Long> {
}