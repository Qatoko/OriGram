package org.telegram.ui.minigames;

import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.UserConfig;

/** Account and lock guard, with no access to chats or peer avatars. */
final class FvsAccount {
    private FvsAccount(){}
    static boolean valid(int account){
        return account>=0&&account==UserConfig.selectedAccount&&UserConfig.getInstance(account).isClientActivated()
                &&!SharedConfig.appLocked&&!SharedConfig.isWaitingForPasscodeEnter;
    }
}
