package com.ashley.ceconomy.api.security;

import com.ashley.ceconomy.compat.FTBTeamsChecker;
import com.ashley.ceconomy.config.CEconomyConfig;
import com.ashley.ceconomy.main.CEconomyMain;
//import com.ashley.cplots.api.util.helper.RegionTeamHelper;
//import com.ashley.cplots.team.RegionTeam;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
import java.util.UUID;

public class SecurityProfile {

    private UUID ownerID = null;
    private String ownerName = "";

    public void setSecurityProfile(SecurityProfile securityProfile) {
        ownerID = securityProfile.getOwnerID();
        ownerName = securityProfile.getOwnerName();
    }

    public void setOwner(Player player) {
        if (player != null) {
            setOwner(player.getUUID(), player.getName().getString());
        }
    }

    public void setOwner(UUID ownerID, String ownerName) {
        String normalizedName = ownerName == null ? "" : ownerName;
        if (!java.util.Objects.equals(this.ownerID, ownerID) || !this.ownerName.equals(normalizedName)) {
            this.ownerID = ownerID;
            this.ownerName = normalizedName;
            if (CEconomyMain.isDebugMode()) {
                System.out.println("SecurityProfile owner set to: " + ownerName + " (" + ownerID + ")");
            }
        }
    }


    public boolean canAccess(UUID playerID) {
        return canAccess(playerID, CEconomyConfig.COMMON.allySecurityAccess.get());
    }

    public boolean canAccessWithoutAllies(UUID playerID) {
        return canAccess(playerID, false);
    }

    private boolean canAccess(UUID playerID, boolean allowAllies) {
        if (!CEconomyConfig.COMMON.securitySystem.get()) {
            return true;
        }


        if (playerID == null) {
            if (CEconomyMain.cplotsLoaded()) {
                return true;
            } else if (CEconomyMain.isDebugMode()) {
                System.out.println("[DEBUG] Access denied: player ID is null.");
            }
            return false;
        }

        if (CEconomyMain.ftbTeamsLoaded() && FTBTeamsAPI.api() != null) {
            try {
                boolean isInTeam = FTBTeamsChecker.isInTeamOfTarget(
                        allowAllies,
                        playerID,
                        ownerID
                );

                if ((CEconomyConfig.COMMON.teammateSecurityAccess.get() && isInTeam) ||
                        (allowAllies && isInTeam)) {
                    return true;
                }
            } catch (Exception e) {
                System.err.println("[ERROR] Failed to check FTBTeams team membership: " + e.getMessage());
                e.printStackTrace();
            }
        }

        return ownerID != null && ownerID.equals(playerID);
    }


    public boolean canAccess(SecurityProfile securityProfile) {
        return canAccess(securityProfile.ownerID);
    }

    public Optional<UUID> getTeamOwnerID() {
        if (CEconomyMain.ftbTeamsLoaded() && ownerID != null) {
            return FTBTeamsChecker.getTeamOwner(ownerID);
        }
        return Optional.empty();
    }

    public void setOwnerID(UUID ownerID) {
        this.ownerID = ownerID;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public UUID getOwnerID() {
        return ownerID;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void readFromNBT(CompoundTag nbt) {
        if (nbt.contains("OwnerID", 11)) { // 11 = NBT type for UUID
            ownerID = nbt.getUUID("OwnerID");
        } else {
            ownerID = null;
        }

        if (nbt.contains("OwnerName", 8)) { // 8 = NBT type for String
            ownerName = nbt.getString("OwnerName");
        } else {
            ownerName = "";
        }
    }



    public void writeToNBT(CompoundTag nbt) {
        if (ownerID != null) {
            nbt.putUUID("OwnerID", ownerID);
        } else {
            nbt.remove("OwnerID");
        }
        if (ownerName != null && !ownerName.isEmpty()) {
            nbt.putString("OwnerName", ownerName);
        } else {
            nbt.remove("OwnerName");
        }
    }


}
