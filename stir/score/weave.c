// Lossless 60/1 ProRes conform from two ordered reels and one 48 kHz master.
// Consume sequential packets. No seeking, resampling, edit point rounding or transcoding.
#include <stdio.h>
#include <stdlib.h>
#include <unistd.h>
#include <libavformat/avformat.h>
#include <libavcodec/avcodec.h>
#include <libavutil/sha.h>
#define CHECK(x) do {if (!(x)) {fprintf(stderr,"line %d: %s\n",__LINE__,#x);return 1;}}while(0)
int main(int argc, char **argv) {
    CHECK(argc==9 && access(argv[4],F_OK)!=0);
    AVFormatContext *in[3]={0}, *out=NULL;
    int track[3],next[2]={0};
    for (int i=0;i<3;i++) {
        CHECK(avformat_open_input(&in[i],argv[i+1],NULL,NULL)>=0);
        CHECK(avformat_find_stream_info(in[i],NULL)>=0);
        track[i]=av_find_best_stream(in[i], i==2?AVMEDIA_TYPE_AUDIO:AVMEDIA_TYPE_VIDEO,-1,-1,NULL,0);
        CHECK(track[i]>=0);
        AVCodecParameters *c=in[i]->streams[track[i]]->codecpar;
        if (i==2) {
            CHECK(c->codec_id==AV_CODEC_ID_PCM_S24LE && c->sample_rate==48000 && c->ch_layout.nb_channels==2);
        } else {
            CHECK(c->codec_id==AV_CODEC_ID_PRORES && c->width==3840 && c->height==2160 && c->codec_tag==MKTAG('a','p','c','h'));
        }
    }
    CHECK(avformat_alloc_output_context2(&out,NULL,"mov",argv[4])>=0);
    AVStream *vs=avformat_new_stream(out,NULL),*as=avformat_new_stream(out,NULL);
    CHECK(vs && as);
    CHECK(avcodec_parameters_copy(vs->codecpar,in[0]->streams[track[0]]->codecpar)>=0);
    CHECK(avcodec_parameters_copy(as->codecpar,in[2]->streams[track[2]]->codecpar)>=0);
    vs->avg_frame_rate=vs->r_frame_rate=(AVRational){60,1};
    vs->time_base=(AVRational){1,60000};
    as->time_base=(AVRational){1,48000};
    as->codecpar->codec_tag=0;
    av_dict_set(&out->metadata,"title",argv[5],0);
    av_dict_set(&out->metadata,"artist","Alex Nicholson",0);
    av_dict_set(&out->metadata,"comment",argv[6],0);
    CHECK(avio_open(&out->pb,argv[4],AVIO_FLAG_WRITE)>=0);
    AVDictionary *options=NULL;
    av_dict_set(&options,"movflags","+write_colr",0);
    CHECK(avformat_write_header(out,&options)>=0);
    CHECK(vs->time_base.num==1 && vs->time_base.den==60000 && as->time_base.num==1 && as->time_base.den==48000);
    AVPacket *pkt=av_packet_alloc();
    struct AVSHA *sha=av_sha_alloc();
    int i=0,j,k,samples=0;
    FILE *table=fopen(argv[7],"wx");
    CHECK(table && pkt && sha);
    fprintf(table,"frame,reel,packet,matchingSHA256\n");
    while(scanf("%d %d",&j,&k)==2){
        CHECK((j==0 || j==1) && k==next[j]++);
        for(;;){
            CHECK(av_read_frame(in[j],pkt)>=0);
            if (pkt->stream_index==track[j])break;
            av_packet_unref(pkt);
        }
        CHECK(pkt->flags&AV_PKT_FLAG_KEY);
        CHECK(av_compare_ts(pkt->pts,in[j]->streams[track[j]]->time_base,k,(AVRational){1,60})==0);
        uint8_t hash[32];
        CHECK(av_sha_init(sha,256)==0);
        av_sha_update(sha,pkt->data,pkt->size);
        av_sha_final(sha,hash);
        fprintf(table,"%d,%s,%d,",i,j?"insert":"original",k);
        for(int q=0;q<32;q++)fprintf(table,"%02x",hash[q]);
        fputc('\n',table);
        pkt->stream_index=vs->index;
        pkt->pts=pkt->dts=i*1000;
        pkt->duration=1000;
        pkt->pos=-1;
        CHECK(av_interleaved_write_frame(out,pkt)>=0);
        ++i;
        while(samples<i*800){
            CHECK(av_read_frame(in[2],pkt)>=0 && pkt->stream_index==track[2] && pkt->size%6==0);
            pkt->stream_index=as->index;
            pkt->pts=pkt->dts=samples;
            pkt->duration=pkt->size/6;
            samples+=pkt->duration;
            pkt->pos=-1;
            CHECK(av_interleaved_write_frame(out,pkt)>=0);
        }
        if(i%600==0)fprintf(stderr,"%d pictures, %d samples\n",i,samples);
    }
    CHECK(i==atoi(argv[8]) && samples==i*800 && next[0]==4680);
    CHECK(av_read_frame(in[2],pkt)==AVERROR_EOF);
    CHECK(av_read_frame(in[1],pkt)==AVERROR_EOF);
    CHECK(av_write_trailer(out)>=0);
    CHECK(avio_closep(&out->pb)>=0 && fclose(table)==0);
    for (int n=0;n<3;n++)avformat_close_input(&in[n]);
    avformat_free_context(out);
    av_packet_free(&pkt);
    av_free(sha);
    return 0;
}
