package ru.sbrf.cpri.agent.service.client;

/** Токен доступа GigaChat: кэшируется до истечения срока. */
public interface GigaChatTokenService {

    String getValidToken();
}
