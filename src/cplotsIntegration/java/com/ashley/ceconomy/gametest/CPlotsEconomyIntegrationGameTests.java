package com.ashley.ceconomy.gametest;

import com.ashley.ceconomy.api.security.*;
import com.ashley.ceconomy.block.entity.*;
import com.ashley.cplots.api.Location;
import com.ashley.cplots.api.util.RegionProfile;
import com.ashley.cplots.api.util.RegionRuleSet;
import com.ashley.cplots.block.entity.RegionProtectorBlockEntity;
import com.ashley.cplots.block.entity.RentAcceptorBlockEntity;
import com.ashley.cplots.compat.EconomyPlots;
import com.ashley.cplots.persistence.PersistentPlots;
import com.ashley.cplots.team.RegionTeam;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

/** Scoped native fixtures using the actual released CPlots provider and tenancy ledger. */
@GameTestHolder("ceconomy_cplots") @PrefixGameTestTemplate(false)
public final class CPlotsEconomyIntegrationGameTests {
    private static BlockEntity reload(GameTestHelper h, BlockEntity old) {
        var level=h.getLevel();var saved=old.saveWithFullMetadata(level.registryAccess());old.setRemoved();
        h.assertTrue(old.isRemoved(),"Removed bank/post still reports live");
        var next=BlockEntity.loadStatic(old.getBlockPos(),old.getBlockState(),saved,level.registryAccess());
        h.assertTrue(next!=null,"Native reload rejected block");level.setBlockEntity(next);next.onLoad();return next;
    }
    @GameTest(templateNamespace="ceconomy_cplots",template="test_empty",timeoutTicks=400)
    public static void actualTenancyVacancyReleaseAndInheritance(GameTestHelper h) {
        PersistentPlots.pause(false);var level=h.getLevel();var origin=new BlockPos(1,1,1);
        h.setBlock(origin,com.ashley.cplots.registry.BlockRegistry.REGION_PROTECTOR.get());
        h.setBlock(origin.north(),com.ashley.cplots.registry.BlockRegistry.RENT_ACCEPTOR.get());
        RegionProtectorBlockEntity protector=h.getBlockEntity(origin);RentAcceptorBlockEntity rent=h.getBlockEntity(origin.north());
        rent.onLoad();protector.onLoad();protector.profile.setType(RegionProfile.Type.COMMERCIAL);
        protector.profile.setOffset(new Location(level,1,0,0));protector.profile.setSize(new Location(level,2,1,1));
        for(int i=0;i<3;i++)protector.profile.getRuleSet().ruleSets[i]=RegionRuleSet.RuleOverrideType.ALLOW;
        protector.markUpdated();protector.checkForRentAcceptors();rent.rentType="Commercial";rent.maxRentHours=24;rent.markUpdated();
        h.setBlock(origin.east(),com.ashley.ceconomy.registry.BlockRegistry.BANK.get());
        h.setBlock(origin.east(2),com.ashley.ceconomy.registry.BlockRegistry.TRADING_POST.get());
        BankBlockEntity bank=h.getBlockEntity(origin.east());TradingPostBlockEntity post=h.getBlockEntity(origin.east(2));
        var original=UUID.randomUUID();bank.setSecurityOwner(original,"original");post.setSecurityOwner(original,"original");
        bank.getCurrencyInventory().setCurrency(4321);post.setItem(0,new ItemStack(Items.EMERALD,17));post.setTradeStack(new ItemStack(Items.EMERALD));post.setTradePrice(91);
        EconomyPlots.synchronize(bank);EconomyPlots.synchronize(post);
        for(var b:List.of(bank,post))h.assertValueEqual(b.getSecurityProfile().getOwnerID(),original,"Initial vacancy released original owner");
        bank=(BankBlockEntity)reload(h,bank);post=(TradingPostBlockEntity)reload(h,post);
        for(var b:List.of(bank,post))h.assertValueEqual(b.getSecurityProfile().getOwnerID(),original,"Initial vacancy owner lost on reload");
        var owner=h.makeMockPlayer(GameType.SURVIVAL);var member=h.makeMockPlayer(GameType.SURVIVAL);var ally=h.makeMockPlayer(GameType.SURVIVAL);var nextOwner=h.makeMockPlayer(GameType.SURVIVAL);
        var team=RegionTeam.create("ceconomy_tenant_"+UUID.randomUUID(),owner,null);team.addMember(member);team.ally(ally);
        var nextTeam=RegionTeam.create("ceconomy_next_"+UUID.randomUUID(),nextOwner,null);
        h.assertTrue(protector.savePlot(),"Scoped template save failed");rent.refillRentTime();rent.setResidentTeam(team);
        EconomyPlots.synchronize(bank);EconomyPlots.synchronize(post);
        for(var b:List.of(bank,post)) {
            h.assertTrue(SecurityHelper.canAccess(member,b,SecurityAction.USE),"Current tenant member denied use");
            h.assertFalse(SecurityHelper.canAccess(member,b,SecurityAction.CONFIGURE),"Ordinary member gained administration");
            h.assertTrue(SecurityHelper.canAccess(owner,b,SecurityAction.CONFIGURE),"Current owner denied administration");
        }
        // CPlots 1.0.25+ makes trading post USE public so customers can trade in rented plots;
        // tenant funds and post administration stay with the tenant team.
        h.assertFalse(SecurityHelper.canAccess(ally,bank,SecurityAction.USE),"Ally gained tenant bank funds");
        h.assertTrue(SecurityHelper.canAccess(ally,post,SecurityAction.USE),"Public trading post refused a customer");
        h.assertFalse(SecurityHelper.canAccess(ally,post,SecurityAction.CONFIGURE),"Ally gained trading post administration");
        var flag=com.ashley.ceconomy.config.CEconomyConfig.COMMON.securitySystem;boolean previous=flag.get();
        try {flag.set(false);h.assertFalse(SecurityHelper.canAccess(ally,bank,SecurityAction.USE),"Disabled local security bypassed actual provider");}
        finally {flag.set(previous);}
        bank=(BankBlockEntity)reload(h,bank);post=(TradingPostBlockEntity)reload(h,post);
        h.assertValueEqual(post.getSecurityProfile().getOwnerID(),owner.getUUID(),"Assigned tenant did not persist");
        rent.emptyRentTime();EconomyPlots.synchronize(bank);EconomyPlots.synchronize(post);
        for(var b:List.of(bank,post))h.assertTrue(b.getSecurityProfile().getOwnerID()==null,"Actual termination failed to release security");
        bank=(BankBlockEntity)reload(h,bank);post=(TradingPostBlockEntity)reload(h,post);
        for(var b:List.of(bank,post))h.assertTrue(b.getSecurityProfile().getOwnerID()==null,"Ended owner resurrected on reload");
        h.assertValueEqual(bank.getCurrencyInventory().getCurrency(),4321L,"Termination lost balance");h.assertValueEqual(post.getItem(0).getCount(),17,"Termination lost stock");
        rent.refillRentTime();rent.setResidentTeam(nextTeam);EconomyPlots.synchronize(bank);EconomyPlots.synchronize(post);
        h.assertTrue(SecurityHelper.canAccess(nextOwner,bank,SecurityAction.USE),"Subsequent tenant denied inherited bank");
        // Trading post USE is public, so the previous tenant is checked on the bank and on post administration.
        h.assertFalse(SecurityHelper.canAccess(owner,bank,SecurityAction.USE),"Previous tenant retained bank access");
        h.assertFalse(SecurityHelper.canAccess(owner,post,SecurityAction.CONFIGURE),"Previous tenant retained post administration");
        h.assertValueEqual(bank.getCurrencyInventory().getCurrency(),4321L,"Inheritance lost balance");h.assertValueEqual(post.getItem(0).getCount(),17,"Inheritance lost stock");h.succeed();
    }
}
