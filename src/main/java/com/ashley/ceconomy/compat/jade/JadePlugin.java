package com.ashley.ceconomy.compat.jade;

import com.ashley.ceconomy.block.TradingPostBlock;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public class JadePlugin implements IWailaPlugin {

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(TradingPostComponentProvider.INSTANCE, TradingPostBlock.class);
    }
}
