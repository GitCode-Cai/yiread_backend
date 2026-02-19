package com.yiread;

import org.springframework.ai.document.MetadataMode;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

@SpringBootApplication
@EnableAsync
@ComponentScan(basePackages = {"com.yiread"})
@Configuration
public class Application implements WebMvcConfigurer {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

    @Value("${ai.url}")
    private String aiUrl;
    @Value("${ai.key}")
    private String aiKey;
    @Value("${storage.ak}")
    private String storageAk;
    @Value("${storage.sk}")
    private String storageSk;
    @Value("${storage.endpoint}")
    private String storageEndpoint;
    @Value("${spring.ai.openai.embedding.options.model:qwen/qwen3-embedding-8b}")
    private String embeddingModelName;
    @Value("${spring.ai.openai.embedding.options.dimensions:0}")
    private int embeddingDimensions;

    @Bean
    public OpenAiApi openAiApi() {
        return OpenAiApi.builder()
                .baseUrl(this.aiUrl)
                .apiKey(this.aiKey)
                .build();
    }

    @Bean
    public OpenAiChatModel llmGemini25Pro(OpenAiApi openAiApi) {
        return OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(OpenAiChatOptions.builder()
                        .model("google/gemini-2.5-pro")
                        .temperature(0.2d)
                        .build())
                .build();
    }

    @Bean
    public OpenAiChatModel llmGemini25Flash(OpenAiApi openAiApi) {
        return OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(OpenAiChatOptions.builder()
                        .model("google/gemini-2.5-flash")
                        .temperature(0.2d)
                        .build())
                .build();
    }

    @Bean
    public OpenAiChatModel llmClaude35Sonnet(OpenAiApi openAiApi) {
        return OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(OpenAiChatOptions.builder()
                        .model("anthropic/claude-3.5-sonnet")
                        .temperature(0.2d)
                        .build())
                .build();
    }

    @Bean
    public EmbeddingModel embeddingModel(OpenAiApi openAiApi) {
        OpenAiEmbeddingOptions.Builder optionsBuilder = OpenAiEmbeddingOptions.builder()
                .model(embeddingModelName)
                .dimensions(embeddingDimensions);
        return new OpenAiEmbeddingModel(openAiApi, MetadataMode.EMBED, optionsBuilder.build());
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**") // 匹配的路径
                .allowedOrigins(
                        "https://yiread.tech",
                        "https://www.yiread.tech",
                        "https://test.yiread.tech",
                        "http://localhost:3000")
                .allowedMethods("POST", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(false)
                .maxAge(3600);
    }

    @Bean
    public S3Client s3Client() {
        AwsBasicCredentials awsCredential = AwsBasicCredentials.create(storageAk, storageSk);

        return S3Client.builder()
                .region(Region.US_EAST_1) // 根据 do 的文档，region 必须设置为 US_EAST_1
                .credentialsProvider(StaticCredentialsProvider.create(awsCredential))
                .endpointOverride(URI.create(this.storageEndpoint))
                .serviceConfiguration(S3Configuration.builder()
                        .chunkedEncodingEnabled(false)
                        .build())
                .build();
    }

    @Bean
    public S3Presigner s3Presigner(S3Client s3Client) {
        return S3Presigner.builder()
                .region(s3Client.serviceClientConfiguration().region())
                .credentialsProvider(s3Client.serviceClientConfiguration().credentialsProvider())
                .endpointOverride(s3Client.serviceClientConfiguration().endpointOverride().orElseThrow())
                .serviceConfiguration(S3Configuration.builder()
                        .pathStyleAccessEnabled(false)
                        .chunkedEncodingEnabled(false)
                        .build())
                .build();
    }

    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
