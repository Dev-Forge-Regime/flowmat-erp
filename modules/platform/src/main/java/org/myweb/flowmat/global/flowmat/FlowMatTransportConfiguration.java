package org.myweb.flowmat.global.flowmat;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

/** How {@link FlowMatClient} reaches FlowMat, and how long it waits before it gives up. */
@Configuration
class FlowMatTransportConfiguration {

    @Bean
    ClientHttpRequestFactory flowMatTransport(@Value("${flowmat.api.connect-timeout:2s}") Duration connectTimeout,
                                              @Value("${flowmat.api.read-timeout:5s}") Duration readTimeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeout);
        factory.setReadTimeout(readTimeout);
        return factory;
    }
}
