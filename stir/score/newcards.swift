        if c.card=="music" {
            g.translateBy(x:0,y:26*(t-0.5))
            centered("Gastronomica",book,212,1786,ivory,-3)
            centered(tag,ii,108,1634,cold)
            mark(1514,1+t*0.18)
            centered("Conceived and directed by Alex Nicholson",ss,65,1370,ivory)
            centered("Developed with substantial AI assistance from ChatGPT and OpenAI Codex",ss,52,1264,pale)
            centered(egg ? "Frédéric Chopin    ·    Waltz in D-flat major, Op. 64, No. 1" :
                     "Johann Sebastian Bach    ·    Goldberg Variations, BWV 988",book,86,1080,ivory,-1)
            centered(egg ? "“Minute Waltz”    ·    Olga Gurevich, piano" : "Variation 8    ·    Kimiko Ishizaka, piano",ss,61,970,ivory)
            centered(egg ? "Musopen    /    Set Chopin Free    ·    Public domain worldwide" :
                     "Open Goldberg Variations    ·    CC0 1.0 Universal",ss,54,871,pale)
            centered("github.com/aljoni/gastronomica",cap,61,713,honey)
            centered("Virtual experiment    /    Procedural surfaces, steam and sound",ss,51,538,ivory)
            centered("Motion and fracture are model approximations. Predictions are unvalidated.",ss,50,440,pale)
            centered("Do not use this film to assess food safety or suitability for consumption.",ss,50,342,pale)
            return
        }
        if c.card=="table" {
            centered("ENDPOINT    /    "+time+"    /    MODEL OUTPUT",cap,50,1810,honey,6)
            centered(egg ? "Temperature and setting":"Where the mass went",book,146,1581,ivory,-2)
            let columns:[CGFloat]=[590,1810,2490,3150]
            for (k,x) in columns.enumerated(){
                let heads=egg ? ["Stirring","Mean","Spread","Aggregated"] : ["Stirring","Retained","Water lost","Fat lost"]
                txt(heads[k],ss,65,x,1344,honey,1,k==0 ? 0:1)
            }
            for (i,series) in [still,pulse,often].enumerated(){
                let r=series.stats.last!,r0=series.stats[0],y:CGFloat=1140-CGFloat(i)*218
                line(576,y+129,3260,y+129,pale.copy(alpha:0.31)!,2)
                let label=["Undisturbed","Every 24 seconds","Every 4 seconds"][i]
                let values=egg ? [label,f(r["meanC"]!)+" °C",f(r["sdC"]!)+" °C",f(r["coagulated"]!*100)+"%"] :
                    [label,f(r["massG"]!)+" g",f(r0["waterG"]!-r["waterG"]!)+" g",f(r["poolFatG"]!,3)+" g"]
                for (k,x) in columns.enumerated(){txt(values[k],book,90,x,y,i==2 ? cold:ivory,0,k==0 ? 0:1)}
            }
            centered(egg ? "Spread is the mass-weighted standard deviation of cell temperatures." :
                     "Losses are measured from the food. Released fat stays in the pan.",ii,67,425,pale)
            centered(egg ? "Aggregation is a share of protein. Curd dimensions remain uncertain." :
                     "Heat transfer and drainage depend on the assumed contact model.",ss,52,296,pale)
            return
        }
