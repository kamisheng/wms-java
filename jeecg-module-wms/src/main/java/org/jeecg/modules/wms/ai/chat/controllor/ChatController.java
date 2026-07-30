package org.jeecg.modules.wms.ai.chat.controllor;

import com.alibaba.fastjson.JSONObject;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jeecg.common.system.api.ISysBaseAPI;
import org.jeecg.common.system.util.JwtUtil;
import org.jeecg.config.shiro.IgnoreAuth;
import org.jeecg.common.util.*;
import org.jeecg.modules.airag.app.entity.AiragApp;
import org.jeecg.modules.airag.app.service.IAiragAppService;
import org.jeecg.modules.airag.app.vo.ChatConversation;
import org.jeecg.modules.airag.app.vo.ChatSendParams;
import org.jeecg.modules.airag.common.vo.MessageHistory;
import org.jeecg.modules.wms.ai.chat.tools.WmsInventoryTools;
import org.jeecg.modules.wms.ai.chat.vo.WmsInventoryQuery;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.QuestionAnswerAdvisor;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.pgvector.PgVectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.validation.Errors;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.springframework.ai.chat.client.advisor.AbstractChatMemoryAdvisor.CHAT_MEMORY_CONVERSATION_ID_KEY;

@RequiredArgsConstructor
@RestController
@RequestMapping("/ai")
@Slf4j
public class ChatController {

    @Resource(name = "chatClientOpenAi") //使用openai
//    @Resource(name = "chatClientOllama") //使用ollama
    public  ChatClient chatClient;
    @Resource
    public IAiragAppService airagAppService;

    @Resource
    private WmsInventoryTools wmsInventoryTools;

    @Resource
    private RedisTemplate redisTemplate;

    @Resource
    private PgVectorStore pgVectorStore;

    @Autowired
    private RedisUtil redisUtil;

    @Autowired
    private ISysBaseAPI sysBaseApi;

    @IgnoreAuth
    @RequestMapping(value = "/chat/send")
    public SseEmitter send(@RequestBody ChatSendParams chatSendParams, HttpServletRequest httpRequest) {
        AssertUtils.assertNotEmpty("参数异常", chatSendParams);
        String userMessage = chatSendParams.getContent();
        AssertUtils.assertNotEmpty("至少发送一条消息", userMessage);
        // 获取会话信息
        String conversationId = chatSendParams.getConversationId();
        if (oConvertUtils.isEmpty(conversationId)) {
            conversationId = UUIDGenerator.generate();
        }
       chatSendParams.setConversationId(conversationId);
       String topicId = oConvertUtils.getString(chatSendParams.getTopicId(), UUIDGenerator.generate());
       String username = getUsername(httpRequest);
       log.info("[ChatController] conversationId={}, username={}, appId={}", conversationId, username, chatSendParams.getAppId());
       chatSendParams.setUsername(username);
        chatSendParams.setTopicId(topicId);

        // 每次会话都生成一个新的,用来缓存emitter
        String requestId = UUIDGenerator.generate();

        SseEmitter emitter = new SseEmitter(-0L);
        // 发送初始思考提示消息
        try {
            // 发送 "> " 消息
            sendMessage(emitter, conversationId, topicId, requestId, "> ","MESSAGE");

            // 发送 "\n> " 消息
            sendMessage(emitter, conversationId, topicId, requestId, "\n> ","MESSAGE");


        } catch (IOException e) {
            emitter.completeWithError(e);
            return emitter;
        }
        List<String> knowIds = null;
        // 获取app信息
        AiragApp app = null;
        if (oConvertUtils.isNotEmpty(chatSendParams.getAppId())) {
            app = airagAppService.getById(chatSendParams.getAppId());
            knowIds = app.getKnowIds();
        }

       Flux<String> flux = null;
       if(app != null){
           if(knowIds != null && !knowIds.isEmpty()) {
               //获取questionAnswerAdvisor
               QuestionAnswerAdvisor questionAnswerAdvisor = getQuestionAnswerAdvisor(knowIds);
               //系统提示词
               String systemMessage = app.getPrompt();
               var spec = chatClient
                       .prompt(chatSendParams.getContent())
                       .user(chatSendParams.getContent())
                       .tools(wmsInventoryTools)
                       .advisors(questionAnswerAdvisor)
                       .advisors(a -> a.param(CHAT_MEMORY_CONVERSATION_ID_KEY, JSONObject.toJSONString(chatSendParams)));
               if (systemMessage != null && !systemMessage.isEmpty()) {
                   spec = spec.system(systemMessage);
               }
               flux = spec.stream().content();
           }else {
               //系统提示词
               String systemMessage = app.getPrompt();
               var spec = chatClient
                       .prompt(chatSendParams.getContent())
                       .user(chatSendParams.getContent())
                       .tools(wmsInventoryTools)
                       .advisors(a -> a.param(CHAT_MEMORY_CONVERSATION_ID_KEY, JSONObject.toJSONString(chatSendParams)));
               if (systemMessage != null && !systemMessage.isEmpty()) {
                   spec = spec.system(systemMessage);
               }
               flux = spec.stream().content();
           }
       }else{
           flux = chatClient
                   .prompt(chatSendParams.getContent())
                   .advisors(a -> a.param(CHAT_MEMORY_CONVERSATION_ID_KEY, JSONObject.toJSONString(chatSendParams)))
                    .stream()
                    .content();
        }

        /**
         * 是否正在思考
         */
        AtomicBoolean isThinking = new AtomicBoolean(false);
        String finalConversationId = conversationId;
        String finalConversationId1 = conversationId;
        String finalConversationId2 = conversationId;
        flux.subscribe(
                data -> {
                    try {
                        // 兼容推理模型
                        if ("<think>".equals(data)) {
                            isThinking.set(true);
                            data = "> ";
                        }
                        if ("</think>".equals(data)) {
                            isThinking.set(false);
                            data = "\n\n";
                        }
                        if (isThinking.get()) {
                            if (null != data && data.contains("\n")) {
                                data = "\n> ";
                            }
                        }

                        sendMessage(emitter, finalConversationId2, topicId, requestId, data,"MESSAGE");
                        //保存会话

                    } catch (IOException e) {
                        emitter.completeWithError(e);
                    }
                },
                error -> {
                    try {
                        // 错误响应
                        sendMessage(emitter, finalConversationId1, topicId, requestId, error.getMessage(),"ERROR");

                        // 发送结束消息
                        sendEndMessage(emitter, finalConversationId1, topicId, requestId);
                    } catch (IOException ioException) {
                        emitter.completeWithError(ioException);
                    }
                },
                () -> {
                    try {
                        // 发送结束消息两次
                        sendEndMessage(emitter, finalConversationId, topicId, requestId);
                        sendEndMessage(emitter, finalConversationId, topicId, requestId);
                    } catch (IOException e) {
                        emitter.completeWithError(e);
                    }
                }
        );

        return emitter;
    }

    // 辅助方法：向客户端发送消息
    private void sendMessage(SseEmitter emitter, String conversationId, String topicId,
                             String requestId, String message,String event) throws IOException {
        Map<String, Object> response = new HashMap<>();
        response.put("conversationId", conversationId);
        response.put("topicId", topicId);
        response.put("requestId", requestId);
        response.put("event", event);

        Map<String, Object> messageData = new HashMap<>();
        messageData.put("message", message);
        response.put("data", messageData);

        String jsonData =  JSONObject.toJSONString(response);
        emitter.send(SseEmitter.event().data(jsonData));
    }
    // 辅助方法：发送结束消息
    private void sendEndMessage(SseEmitter emitter, String conversationId, String topicId,
                                String requestId) throws IOException {
        Map<String, Object> endResponse = new HashMap<>();
        endResponse.put("event", "MESSAGE_END");
        endResponse.put("flowId", null);
        endResponse.put("requestId", requestId);
        endResponse.put("conversationId", conversationId);
        endResponse.put("topicId", topicId);
        endResponse.put("data", null);

        String endJson =  JSONObject.toJSONString(endResponse);
        emitter.send(SseEmitter.event().data(endJson));
    }

    private String getUsername(HttpServletRequest httpRequest) {
        try {
            TokenUtils.getTokenByRequest();
            String token;
            if(null != httpRequest){
                token = TokenUtils.getTokenByRequest(httpRequest);
            }else{
                token = TokenUtils.getTokenByRequest();
            }
            if (TokenUtils.verifyToken(token, sysBaseApi, redisUtil)) {
                return JwtUtil.getUsername(token);
            }
        } catch (Exception e) {
            return null;
        }
        return null;
    }
    /**
     * 获取questionAnswerAdvisor 对象
     * @param knowIds 知识库ids
     * @return
     */
    private QuestionAnswerAdvisor getQuestionAnswerAdvisor(List<String>  knowIds){
        StringBuffer expression = new StringBuffer();
        Iterator<String> iterator = knowIds.iterator();
        //通过下边迭代器拼接字符串 最终拼接字符串为：knowledgeId == 'xx' || knowledgeId == 'yy || ...'
        while (iterator.hasNext()){
            String knowId = iterator.next();
            expression.append("knowledgeId == '" + knowId + "'");
            if(iterator.hasNext()){
                expression.append(" || ");
            }
        }

        QuestionAnswerAdvisor questionAnswerAdvisor = new QuestionAnswerAdvisor(
                pgVectorStore, // 向量库
                SearchRequest.builder() // 向量检索的请求参数
                        .similarityThreshold(0.5d) // 相似度阈值
                        .filterExpression(expression.toString())
                        .topK(2) // 返回的文档片段数量
                        .build()
        );
        return questionAnswerAdvisor;

    }
}
