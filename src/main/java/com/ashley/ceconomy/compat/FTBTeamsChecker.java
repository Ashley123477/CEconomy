package com.ashley.ceconomy.compat;

import com.ashley.ceconomy.main.CEconomyMain;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.data.PartyTeam;

import java.util.Optional;
import java.util.UUID;

public class FTBTeamsChecker {

    private static final boolean IS_FTBTEAMS_LOADED = CEconomyMain.ftbTeamsLoaded();
    private static final FTBTeamsAPI.API API = IS_FTBTEAMS_LOADED ? FTBTeamsAPI.api() : null;

    public static boolean isInTeamOfTarget(boolean checkAlly, UUID sourcePlayerID, UUID targetPlayerID) {
        if (!IS_FTBTEAMS_LOADED || API == null) {
            return false; // Ensure API is not null before using
        }

        Optional<Team> sourceTeam = API.getManager().getTeamForPlayerID(sourcePlayerID);
        Optional<Team> targetTeam = API.getManager().getTeamForPlayerID(targetPlayerID);

        if (targetTeam.isPresent()) {
            if (checkAlly && targetTeam.get().isPartyTeam()) {
                PartyTeam partyTeam = (PartyTeam) targetTeam.get();
                return partyTeam.isAllyOrBetter(sourcePlayerID);
            }

            if (sourceTeam.isPresent()) {
                return sourceTeam.get().equals(targetTeam.get());
            }
        }

        return false;
    }

    public static Optional<UUID> getTeamOwner(UUID playerID) {
        if (!IS_FTBTEAMS_LOADED || API == null || playerID == null) {
            return Optional.empty();
        }

        Optional<Team> team = API.getManager().getTeamForPlayerID(playerID);

        if (team.isPresent() && team.get().isPartyTeam()) {
            PartyTeam partyTeam = (PartyTeam) team.get();
            return Optional.ofNullable(partyTeam.getOwner());
        }

        return Optional.empty();
    }
}
