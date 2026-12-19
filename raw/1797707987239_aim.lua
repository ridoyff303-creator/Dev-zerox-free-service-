-- CYBER AIM TRAINER
-- Practice-only module for your own Aim Trainer app.
-- Does not interact with or modify third-party games.

local Aim = {
    enabled = false,
    score = 0,
    hits = 0,
    shots = 0
}

function Aim.on()
    Aim.enabled = true
    return true
end

function Aim.off()
    Aim.enabled = false
    return true
end

function Aim.reset()
    Aim.score = 0
    Aim.hits = 0
    Aim.shots = 0
end

function Aim.recordShot(hit)
    if not Aim.enabled then
        return false, "Aim trainer is OFF"
    end

    Aim.shots = Aim.shots + 1
    if hit == true then
        Aim.hits = Aim.hits + 1
        Aim.score = Aim.score + 100
    end
    return true
end

function Aim.accuracy()
    if Aim.shots == 0 then return 0 end
    return (Aim.hits / Aim.shots) * 100
end

function Aim.getStats()
    return {
        enabled = Aim.enabled,
        score = Aim.score,
        hits = Aim.hits,
        shots = Aim.shots,
        accuracy = Aim.accuracy()
    }
end

return Aim
