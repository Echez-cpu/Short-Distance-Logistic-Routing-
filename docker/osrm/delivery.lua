-- Lieferprofil: Standard-Autoprofil plus Rechtsabbiege-Präferenz (FR-03).
--
-- Die Strafen gehen nur in turn.weight (Routenwahl) ein, nicht in turn.duration.
-- Fahrzeiten, ETAs und Zeitfenster bleiben dadurch realistisch.
-- Nach Änderungen: docker compose up -d --build (der Graph wird neu gebaut).

local LEFT_TURN_PENALTY = 30 -- Sekunden für einen vollen Linksabbieger
local U_TURN_PENALTY = 60    -- Sekunden, zusätzlich zu u_turn_penalty aus car.lua

package.path = '/opt/?.lua;' .. package.path
local car = dofile('/opt/car.lua')

local function process_turn(profile, turn)
  car.process_turn(profile, turn)

  if turn.is_u_turn then
    turn.weight = turn.weight + U_TURN_PENALTY
  elseif turn.angle < 0 and turn.number_of_roads > 2
     and not turn.source_is_roundabout and not turn.target_is_roundabout then
    -- Gleiche Kurve wie in car.lua: fast geradeaus kostet kaum etwas, 90 Grad fast alles.
    local sharpness = 1 / (1 + math.exp(-(13 * math.abs(turn.angle) / 180 - 3.25)))
    turn.weight = turn.weight + LEFT_TURN_PENALTY * sharpness
  end

  -- car.lua markiert gesperrte Übergänge mit max_turn_weight; nicht darüber hinausgehen.
  turn.weight = math.min(turn.weight, constants.max_turn_weight)
end

return {
  setup = car.setup,
  process_way = car.process_way,
  process_node = car.process_node,
  process_turn = process_turn
}
