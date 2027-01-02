package org.myweb.flowmat.standin;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Some tests send a request while they hold a transaction of their own open, to make another request wait. That transaction was there
 * before the service was asked, so it is not held against the service.
 */
@Component
class OpenTransactionFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            SignedIn.mayAskInATransaction(request);
        }
        chain.doFilter(request, response);
    }
}
