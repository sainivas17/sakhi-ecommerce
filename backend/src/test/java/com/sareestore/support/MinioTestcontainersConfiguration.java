package com.sareestore.support;

import com.sareestore.media.domain.StorageProperties;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.services.s3.S3Client;

/** Real object storage in Docker, with an empty bucket. Shared like the Postgres container. */
@TestConfiguration(proxyBeanMethods = false)
public class MinioTestcontainersConfiguration {

  /** The same build as docker-compose.yml. */
  private static final DockerImageName MINIO_IMAGE =
      DockerImageName.parse(
              "cgr.dev/chainguard/minio"
                  + "@sha256:18c8fa28697b25e0f34c6faae171079e88a03efb8e76a21d3b5d07b4e3cbef3e")
          .asCompatibleSubstituteFor("minio/minio");

  @Bean
  MinIOContainer minioContainer() {
    return new MinIOContainer(MINIO_IMAGE);
  }

  @Bean
  DynamicPropertyRegistrar storageProperties(MinIOContainer minio) {
    return registry -> {
      registry.add("sareestore.storage.endpoint", minio::getS3URL);
      registry.add("sareestore.storage.access-key", minio::getUserName);
      registry.add("sareestore.storage.secret-key", minio::getPassword);
    };
  }

  @Bean
  InitializingBean bucket(S3Client s3Client, StorageProperties properties) {
    return () -> s3Client.createBucket(request -> request.bucket(properties.bucket()));
  }
}
