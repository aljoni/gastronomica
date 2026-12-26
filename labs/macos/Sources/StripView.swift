import Foundation

/// Detached material observations in world orientation, ordered along the initial axis.
struct StripNode: Codable, Equatable, Sendable {
    let xMm,liftMm:Double
}
struct StripStation: Codable, Equatable, Sendable {
    let id:Int
    let xMm,liftMm,gapMm,slope,thicknessMm,widthMm,lean,contact:Double
    let lengthMm,strain,naturalPerM,curvaturePerM,rigidityNm2,reactionN:Double
    let wet,fluxWm2,conductance:Double
    let regions:[LabRegion]
}
struct PoolView: Codable, Equatable, Sendable {
    let areaMm2,temperatureC,waterG,lipidG,vaporGPS,panC,depthMm:Double
    let dripG,evaporatedG,lipidJ,dripJ,toFoodJ,panJ,directJ,airJ,vaporJ,enthalpyJ:Double
    let capacityJPerK,powerW,suppliedJ,lossJ,plateResidualJ,residualG,residualJ:Double
}
struct StripView: Codable, Equatable, Sendable {
    let mode:String
    var title:String {
        switch mode {
        case "oneway":return "Bend only"
        case "dry":return "Gap contact"
        case "finite":return "Finite pan"
        default:return "Coupled"
        }
    }
    let piece:Int
    let limited:Bool
    let lengthMm,spanMm,referenceMm,contact,areaMm2,maxLiftMm:Double
    let lipidG,lipidJ:Double
    let stations:[StripStation]
    let nodes,points:[StripNode]
    let pool:PoolView?
}
